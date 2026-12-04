# Unity Quest controller

`Esp32UnityController` connects to the ESP32 WebSocket, selects the `unity`
driver, and exposes control methods for other Unity scripts.

## Setup

1. In Unity, install NativeWebSocket using Package Manager > Add package from
   git URL: `https://github.com/endel/NativeWebSocket.git#upm`.
2. Copy `Esp32UnityController.cs` into the Unity project's `Assets/Scripts`
   folder.
3. Add the component to a GameObject in the active scene. Its default address
   is `192.168.4.1:81`; change the host in the Inspector if the ESP32 uses a
   different address.
4. Connect the Quest to the ESP32 access point `Proyecto-Autito` before running
   the scene.
5. Call `SetControls(steering, throttle)` and `SetReverse(reverse)` from the
   XR input script.

`steering` and `throttle` are clamped to `[-1, 1]`. Negative throttle requests
braking, positive throttle accelerates, and steering below/above zero turns
left/right. `SetReverse(true)` selects reverse; `false` selects drive.

The component reconnects every two seconds after a connection loss and sends
the driver selection plus neutral control when the connection is established.
The firmware does not currently stop the vehicle automatically when the
WebSocket disconnects, so do not treat reconnection as a vehicle failsafe.

## Camera frames over UDP

Copy `Esp32CameraReceiver.cs` into `Assets/Scripts` and add it to a GameObject.
Its default host is `192.168.4.1` and UDP port is `5005`. The component sends
`START` when enabled and `STOP` when disabled or destroyed.

Subscribe to `FrameReceived` to receive the latest Unity `Texture2D`, or read
`LatestFrame`. The receiver reassembles fragment headers `AEC1`, discards
incomplete frames and updates no more than the latest complete JPEG.

For a UI preview, assign `LatestFrame` to a `RawImage.texture` in the
`FrameReceived` callback. For a 3D surface, assign it to the material's
`mainTexture` property.