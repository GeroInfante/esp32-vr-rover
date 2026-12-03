using System;
using System.Collections.Generic;
using System.Net;
using System.Net.Sockets;
using System.Threading;
using System.Threading.Tasks;
using UnityEngine;

public sealed class Esp32CameraReceiver : MonoBehaviour
{
    [SerializeField] private string host = "192.168.4.1";
    [SerializeField] private int cameraPort = 5005;
    [SerializeField] private float frameTimeoutSeconds = 1f;

    private const int UdpPayloadSize = 1384;
    private const int MaxUdpPartCount = 512;

    private readonly Dictionary<uint, PendingFrame> pendingFrames =
        new Dictionary<uint, PendingFrame>();

    private readonly Queue<byte[]> decodedQueue = new Queue<byte[]>();

    private UdpClient udpClient;
    private CancellationTokenSource receiveCancellation;
    private Task receiveTask;
    private float nextKeepAlive;

    public Texture2D LatestFrame { get; private set; }

    public event Action<Texture2D> FrameReceived;

    private void OnEnable()
    {
        StartReceiver();
    }

    private void OnDisable()
    {
        StopReceiver();
    }

    private void OnDestroy()
    {
        StopReceiver();
    }

    private void Update()
    {
        byte[] jpeg;
        lock (decodedQueue)
        {
            if (decodedQueue.Count == 0)
            {
                jpeg = null;
            }
            else
            {
                jpeg = decodedQueue.Dequeue();
            }
        }

        if (jpeg != null)
        {
            if (LatestFrame == null)
            {
                LatestFrame = new Texture2D(2, 2, TextureFormat.RGB24, false);
            }

            if (LatestFrame.LoadImage(jpeg, false))
            {
                FrameReceived?.Invoke(LatestFrame);
            }
        }

        if (udpClient != null && Time.unscaledTime >= nextKeepAlive)
        {
            nextKeepAlive = Time.unscaledTime + 2f;
            _ = SendCommandAsync("START");
        }

        ExpirePendingFrames();
    }

    public void StartReceiver()
    {
        if (receiveCancellation != null)
        {
            return;
        }

        try
        {
            udpClient = new UdpClient(new IPEndPoint(IPAddress.Any, 0));
            receiveCancellation = new CancellationTokenSource();
            receiveTask = ReceiveLoopAsync(receiveCancellation.Token);
            nextKeepAlive = 0f;
        }
        catch (Exception exception)
        {
            Debug.LogWarning($"ESP32 camera UDP: {exception.Message}");
        }
    }

    public void StopReceiver()
    {
        _ = SendCommandAsync("STOP");

        receiveCancellation?.Cancel();
        receiveCancellation = null;
        udpClient?.Close();
        udpClient = null;

        lock (decodedQueue)
        {
            decodedQueue.Clear();
        }

        pendingFrames.Clear();
    }

    private async Task SendCommandAsync(string command)
    {
        if (udpClient == null || !IPAddress.TryParse(host, out IPAddress address))
        {
            return;
        }

        try
        {
            byte[] data = System.Text.Encoding.ASCII.GetBytes(command);
            await udpClient.SendAsync(data, data.Length,
                new IPEndPoint(address, cameraPort));
        }
        catch (ObjectDisposedException)
        {
        }
        catch (Exception exception)
        {
            Debug.LogWarning($"ESP32 camera UDP: {exception.Message}");
        }
    }

    private async Task ReceiveLoopAsync(CancellationToken cancellationToken)
    {
        await SendCommandAsync("START");

        while (!cancellationToken.IsCancellationRequested)
        {
            try
            {
                UdpReceiveResult result = await udpClient.ReceiveAsync();
                ProcessPacket(result.Buffer);
            }
            catch (ObjectDisposedException)
            {
                break;
            }
            catch (SocketException)
            {
                if (!cancellationToken.IsCancellationRequested)
                {
                    await Task.Delay(100, cancellationToken);
                }
            }
            catch (OperationCanceledException)
            {
                break;
            }
        }
    }

    private void ProcessPacket(byte[] packet)
    {
        if (packet.Length < 16 ||
            packet[0] != (byte)'A' || packet[1] != (byte)'E' ||
            packet[2] != (byte)'C' || packet[3] != (byte)'1')
        {
            return;
        }

        uint frameId = ReadUInt32(packet, 4);
        uint frameLength = ReadUInt32(packet, 8);
        ushort partIndex = ReadUInt16(packet, 12);
        ushort partCount = ReadUInt16(packet, 14);

        if (frameLength == 0 ||
            frameLength > (uint)(UdpPayloadSize * MaxUdpPartCount) ||
            partCount == 0 || partCount > MaxUdpPartCount || partIndex >= partCount)
        {
            return;
        }

        if (!pendingFrames.TryGetValue(frameId, out PendingFrame frame) ||
            frame.FrameLength != frameLength || frame.PartCount != partCount)
        {
            frame = new PendingFrame(frameLength, partCount);
            pendingFrames[frameId] = frame;
        }

        int payloadLength = packet.Length - 16;
        int destinationOffset = partIndex * UdpPayloadSize;
        if (destinationOffset + payloadLength > frameLength)
        {
            return;
        }

        Array.Copy(packet, 16, frame.Data, destinationOffset, payloadLength);
        if (!frame.Received[partIndex])
        {
            frame.Received[partIndex] = true;
            frame.ReceivedCount++;
        }

        frame.LastUpdate = Time.unscaledTime;

        if (frame.ReceivedCount == frame.PartCount)
        {
            byte[] jpeg = new byte[frameLength];
            Array.Copy(frame.Data, jpeg, frameLength);
            pendingFrames.Remove(frameId);

            lock (decodedQueue)
            {
                if (decodedQueue.Count >= 2)
                {
                    decodedQueue.Clear();
                }
                decodedQueue.Enqueue(jpeg);
            }
        }
    }

    private void ExpirePendingFrames()
    {
        float now = Time.unscaledTime;
        var expired = new List<uint>();

        foreach (KeyValuePair<uint, PendingFrame> pair in pendingFrames)
        {
            if (now - pair.Value.LastUpdate > frameTimeoutSeconds)
            {
                expired.Add(pair.Key);
            }
        }

        foreach (uint frameId in expired)
        {
            pendingFrames.Remove(frameId);
        }
    }

    private static uint ReadUInt32(byte[] data, int offset)
    {
        return (uint)data[offset] |
               ((uint)data[offset + 1] << 8) |
               ((uint)data[offset + 2] << 16) |
               ((uint)data[offset + 3] << 24);
    }

    private static ushort ReadUInt16(byte[] data, int offset)
    {
        return (ushort)(data[offset] | (data[offset + 1] << 8));
    }

    private sealed class PendingFrame
    {
        public readonly uint FrameLength;
        public readonly ushort PartCount;
        public readonly byte[] Data;
        public readonly bool[] Received;
        public int ReceivedCount;
        public float LastUpdate;

        public PendingFrame(uint frameLength, ushort partCount)
        {
            FrameLength = frameLength;
            PartCount = partCount;
            Data = new byte[frameLength];
            Received = new bool[partCount];
            LastUpdate = Time.unscaledTime;
        }
    }
}
