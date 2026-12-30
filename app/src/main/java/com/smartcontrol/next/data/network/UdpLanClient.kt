package com.smartcontrol.next.data.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets

data class UdpIncomingPacket(
    val ip: String,
    val port: Int,
    val payload: String
)

/**
 * UDP discovery/fallback channel matching original firmware ports:
 * Phone listens on 10181, device listens on 10182.
 */
class UdpLanClient(private val scope: CoroutineScope) {

    private val _packets = MutableSharedFlow<UdpIncomingPacket>(extraBufferCapacity = 64)
    val packets: SharedFlow<UdpIncomingPacket> = _packets.asSharedFlow()

    private var listenerJob: Job? = null

    @Volatile
    private var socket: DatagramSocket? = null

    fun startListening() {
        if (listenerJob?.isActive == true) return
        listenerJob = scope.launch(Dispatchers.IO) {
            var ds: DatagramSocket? = null
            try {
                ds = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 500
                    bind(InetSocketAddress(PHONE_UDP_PORT))
                }
                socket = ds
                val buffer = ByteArray(2048)
                val packet = DatagramPacket(buffer, buffer.size)
                while (isActive) {
                    try {
                        packet.length = buffer.size
                        ds.receive(packet)
                        val ip = packet.address?.hostAddress ?: continue
                        val payload = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                        _packets.tryEmit(UdpIncomingPacket(ip, packet.port, payload))
                    } catch (_: SocketTimeoutException) {
                        // periodic loop tick to check coroutine cancellation
                    } catch (_: Exception) {
                        // ignore transient packet error
                    }
                }
            } catch (_: Exception) {
                // port bind error ignored gracefully
            } finally {
                if (socket === ds) socket = null
                runCatching { ds?.close() }
            }
        }
    }

    fun sendBroadcast(payload: String, targetHost: String = "255.255.255.255") {
        scope.launch(Dispatchers.IO) {
            val bytes = payload.toByteArray(StandardCharsets.UTF_8)
            runCatching {
                val addr = InetAddress.getByName(targetHost)
                val packet = DatagramPacket(bytes, bytes.size, addr, DEVICE_UDP_PORT)
                val active = socket
                if (active != null && !active.isClosed) {
                    active.send(packet)
                } else {
                    DatagramSocket().use { temp ->
                        temp.broadcast = true
                        temp.send(packet)
                    }
                }
            }
        }
    }

    fun stop() {
        listenerJob?.cancel()
        listenerJob = null
        runCatching { socket?.close() }
        socket = null
    }

    companion object {
        const val PHONE_UDP_PORT = 10181
        const val DEVICE_UDP_PORT = 10182
    }
}
