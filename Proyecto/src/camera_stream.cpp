#include "web_control_interface.h"

#include <Arduino.h>
#include <WiFi.h>
#include <esp_camera.h>
#include <esp_http_server.h>
#include <lwip/sockets.h>
#include <WiFiUdp.h>

namespace {
constexpr uint16_t cameraHttpPort = 82;
constexpr uint16_t cameraUdpPort = 5005;
constexpr uint16_t udpPayloadSize = 1384;
constexpr uint16_t udpMaxPartCount = 512;
constexpr char udpMagic[] = {'A', 'E', 'C', '1'};
constexpr char multipartBoundary[] = "frame";
constexpr int cameraPinPwdn = 32;
constexpr int cameraPinReset = -1;
constexpr int cameraPinXclk = 0;
constexpr int cameraPinSiod = 26;
constexpr int cameraPinSioc = 27;
constexpr int cameraPinY9 = 35;
constexpr int cameraPinY8 = 34;
constexpr int cameraPinY7 = 39;
constexpr int cameraPinY6 = 36;
constexpr int cameraPinY5 = 21;
constexpr int cameraPinY4 = 19;
constexpr int cameraPinY3 = 18;
constexpr int cameraPinY2 = 5;
constexpr int cameraPinVsync = 25;
constexpr int cameraPinHref = 23;
constexpr int cameraPinPclk = 22;

httpd_handle_t cameraHttpServer = nullptr;
WiFiUDP cameraUdp;
bool cameraReady = false;
bool udpStreaming = false;
IPAddress udpTargetAddress;
uint16_t udpTargetPort = 0;
uint32_t udpFrameId = 0;

void writeLittleEndian32(uint8_t *output, uint32_t value) {
  output[0] = static_cast<uint8_t>(value);
  output[1] = static_cast<uint8_t>(value >> 8);
  output[2] = static_cast<uint8_t>(value >> 16);
  output[3] = static_cast<uint8_t>(value >> 24);
}

void writeLittleEndian16(uint8_t *output, uint16_t value) {
  output[0] = static_cast<uint8_t>(value);
  output[1] = static_cast<uint8_t>(value >> 8);
}

void handleUdpCommands() {
  const int packetSize = cameraUdp.parsePacket();
  if (packetSize <= 0) return;

  char command[33] = {};
  const int readLength = cameraUdp.read(command, sizeof(command) - 1);
  cameraUdp.clear();
  if (readLength <= 0) return;

  command[readLength] = '\0';
  if (strcmp(command, "START") == 0) {
    udpTargetAddress = cameraUdp.remoteIP();
    udpTargetPort = cameraUdp.remotePort();
    udpStreaming = true;
    Serial.printf("[Camera UDP] Streaming iniciado para %s:%u\n",
                  udpTargetAddress.toString().c_str(), udpTargetPort);
  } else if (strcmp(command, "STOP") == 0) {
    udpStreaming = false;
    udpTargetPort = 0;
    Serial.println("[Camera UDP] Streaming detenido");
  }
}

void sendUdpFrame(const camera_fb_t *frame) {
  if (!udpStreaming || frame == nullptr || frame->len == 0) return;

  const uint32_t frameLength = frame->len;
  const uint32_t requiredPartCount =
      (frameLength + udpPayloadSize - 1) / udpPayloadSize;
  if (requiredPartCount > udpMaxPartCount) {
    Serial.printf("[Camera UDP] Frame demasiado grande: %lu bytes (%lu partes)\n",
                  static_cast<unsigned long>(frameLength),
                  static_cast<unsigned long>(requiredPartCount));
    return;
  }
  const uint16_t partCount = static_cast<uint16_t>(requiredPartCount);
  const uint32_t frameId = ++udpFrameId;

  for (uint16_t partIndex = 0; partIndex < partCount; ++partIndex) {
    const uint32_t offset = static_cast<uint32_t>(partIndex) * udpPayloadSize;
    const uint16_t payloadLength = static_cast<uint16_t>(
        frameLength - offset < udpPayloadSize
            ? frameLength - offset
            : udpPayloadSize);

    uint8_t packet[4 + 4 + 4 + 2 + 2 + udpPayloadSize];
    memcpy(packet, udpMagic, sizeof(udpMagic));
    writeLittleEndian32(packet + 4, frameId);
    writeLittleEndian32(packet + 8, frameLength);
    writeLittleEndian16(packet + 12, partIndex);
    writeLittleEndian16(packet + 14, partCount);
    memcpy(packet + 16, frame->buf + offset, payloadLength);

    cameraUdp.beginPacket(udpTargetAddress, udpTargetPort);
    cameraUdp.write(packet, 16 + payloadLength);
    cameraUdp.endPacket();
  }
}

esp_err_t streamHandler(httpd_req_t *request) {
  if (!cameraReady) {
    httpd_resp_set_status(request, "503 Service Unavailable");
    httpd_resp_set_type(request, "text/plain");
    return httpd_resp_sendstr(request, "Camera is not initialized");
  }

  char contentType[64];
  snprintf(contentType, sizeof(contentType),
           "multipart/x-mixed-replace;boundary=%s", multipartBoundary);
  httpd_resp_set_type(request, contentType);
  httpd_resp_set_hdr(request, "Cache-Control", "no-store");

  // Sin Nagle: cada fotograma sale apenas se envia, sin esperar el ACK del anterior.
  const int socket = httpd_req_to_sockfd(request);
  const int noDelay = 1;
  setsockopt(socket, IPPROTO_TCP, TCP_NODELAY, &noDelay, sizeof(noDelay));

  bool firstFrame = true;
  uint32_t frameCount = 0;
  uint32_t statsStart = millis();

  while (true) {
    camera_fb_t *frame = esp_camera_fb_get();
    if (frame == nullptr) {
      Serial.println("[Camera] Frame capture failed");
      return ESP_FAIL;
    }

    // El "\r\n" que cierra el fotograma anterior va junto con este encabezado:
    // dos envios por fotograma en lugar de tres.
    char partHeader[100];
    const int headerLength = snprintf(
        partHeader, sizeof(partHeader),
        "%s--%s\r\nContent-Type: image/jpeg\r\nContent-Length: %u\r\n\r\n",
        firstFrame ? "" : "\r\n", multipartBoundary,
        static_cast<unsigned int>(frame->len));
    firstFrame = false;

    esp_err_t result = httpd_resp_send_chunk(request, partHeader, headerLength);
    if (result == ESP_OK) {
      result = httpd_resp_send_chunk(request,
                                     reinterpret_cast<const char *>(frame->buf),
                                     frame->len);
    }
    const size_t frameLength = frame->len;
    esp_camera_fb_return(frame);
    if (result != ESP_OK) break;

    ++frameCount;
    const uint32_t elapsed = millis() - statsStart;
    if (elapsed >= 5000) {
      Serial.printf("[Camera] %.1f fps | ultimo frame %u bytes\n",
                    frameCount * 1000.0f / elapsed,
                    static_cast<unsigned int>(frameLength));
      frameCount = 0;
      statsStart = millis();
    }
  }

  return ESP_OK;
}

esp_err_t healthHandler(httpd_req_t *request) {
  sensor_t *sensor = cameraReady ? esp_camera_sensor_get() : nullptr;
  char body[96];
  snprintf(body, sizeof(body), "{\"camera\":\"%s\",\"sensor_pid\":\"%04x\"}",
           cameraReady ? "ready" : "unavailable",
           sensor != nullptr ? sensor->id.PID : 0);
  httpd_resp_set_type(request, "application/json");
  httpd_resp_set_hdr(request, "Access-Control-Allow-Origin", "*");
  httpd_resp_set_hdr(request, "Cache-Control", "no-store");
  return httpd_resp_send(request, body, HTTPD_RESP_USE_STRLEN);
}

bool initializeCamera() {
  camera_config_t config = {};
  // La camara usa canales dedicados; el control de motores corre en otra placa.
  config.ledc_channel = LEDC_CHANNEL_7;
  config.ledc_timer = LEDC_TIMER_3;
  config.pin_d0 = cameraPinY2;
  config.pin_d1 = cameraPinY3;
  config.pin_d2 = cameraPinY4;
  config.pin_d3 = cameraPinY5;
  config.pin_d4 = cameraPinY6;
  config.pin_d5 = cameraPinY7;
  config.pin_d6 = cameraPinY8;
  config.pin_d7 = cameraPinY9;
  config.pin_xclk = cameraPinXclk;
  config.pin_pclk = cameraPinPclk;
  config.pin_vsync = cameraPinVsync;
  config.pin_href = cameraPinHref;
  config.pin_sscb_sda = cameraPinSiod;
  config.pin_sscb_scl = cameraPinSioc;
  config.pin_pwdn = cameraPinPwdn;
  config.pin_reset = cameraPinReset;
  config.xclk_freq_hz = 20000000;
  config.pixel_format = PIXFORMAT_JPEG;
  // Con PSRAM disponible se pueden mantener dos buffers de mayor resolucion.
  config.frame_size = psramFound() ? FRAMESIZE_VGA : FRAMESIZE_QVGA;
  // 0-63: valores mas altos reducen calidad y tamano; 30 aligera los frames UDP.
  config.jpeg_quality = 30;
  // Dos buffers: la camara captura el proximo fotograma mientras se envia el actual.
  config.fb_count = 2;
  config.fb_location = psramFound() ? CAMERA_FB_IN_PSRAM : CAMERA_FB_IN_DRAM;
  config.grab_mode = CAMERA_GRAB_LATEST;

  esp_err_t result = esp_camera_init(&config);
  if (result != ESP_OK) {
    // Si no alcanza la RAM interna para dos buffers, se vuelve a uno solo.
    Serial.printf("[Camera] Init con 2 buffers fallo (0x%x), reintento con 1\n", result);
    esp_camera_deinit();
    config.fb_count = 1;
    config.grab_mode = CAMERA_GRAB_WHEN_EMPTY;
    result = esp_camera_init(&config);
  }
  if (result != ESP_OK) {
    Serial.printf("[Camera] Initialization failed: 0x%x\n", result);
    return false;
  }

  sensor_t *sensor = esp_camera_sensor_get();
  if (sensor != nullptr) {
    Serial.printf("[Camera] Sensor PID: 0x%04x\n", sensor->id.PID);
  }
  Serial.printf("[Camera] Initialized at %s JPEG, %u buffer(s)\n",
                psramFound() ? "VGA" : "QVGA", static_cast<unsigned int>(config.fb_count));
  return true;
}

bool startCameraHttpServer() {
  httpd_config_t config = HTTPD_DEFAULT_CONFIG();
  config.server_port = cameraHttpPort;
  config.ctrl_port = cameraHttpPort + 1;

  if (httpd_start(&cameraHttpServer, &config) != ESP_OK) {
    Serial.println("[Camera] Failed to start HTTP server");
    return false;
  }

  httpd_uri_t streamUri = {};
  streamUri.uri = "/stream";
  streamUri.method = HTTP_GET;
  streamUri.handler = streamHandler;
  if (httpd_register_uri_handler(cameraHttpServer, &streamUri) != ESP_OK) {
    Serial.println("[Camera] Failed to register /stream");
    return false;
  }

  httpd_uri_t healthUri = {};
  healthUri.uri = "/health";
  healthUri.method = HTTP_GET;
  healthUri.handler = healthHandler;
  if (httpd_register_uri_handler(cameraHttpServer, &healthUri) != ESP_OK) {
    Serial.println("[Camera] Failed to register /health");
    return false;
  }

  Serial.printf("[Camera] Health: http://%s:%u/health\n",
                WiFi.softAPIP().toString().c_str(), cameraHttpPort);
  Serial.printf("[Camera] Stream: http://%s:%u/stream\n",
                WiFi.softAPIP().toString().c_str(), cameraHttpPort);
  return true;
}
} // namespace

void iniciarStreamCamara() {
  Serial.println("[Camera] Inicializando sensor...");
  cameraReady = initializeCamera();
  Serial.printf("[Camera] Resultado: %s\n", cameraReady ? "lista" : "fallo");
  if (!startCameraHttpServer()) {
    Serial.println("[Camera] No se pudo iniciar el servidor HTTP de video");
  }

  if (cameraUdp.begin(cameraUdpPort)) {
    Serial.printf("[Camera UDP] Puerto iniciado: %u\n", cameraUdpPort);
  } else {
    Serial.println("[Camera UDP] No se pudo iniciar el socket");
  }
}

void actualizarStreamCamara() {
  if (!cameraReady) return;

  handleUdpCommands();
  if (!udpStreaming) return;

  camera_fb_t *frame = esp_camera_fb_get();
  if (frame == nullptr) {
    Serial.println("[Camera UDP] Frame capture failed");
    return;
  }

  sendUdpFrame(frame);
  esp_camera_fb_return(frame);
}