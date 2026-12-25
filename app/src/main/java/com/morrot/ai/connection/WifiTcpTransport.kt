package com.morrot.ai.connection

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

class WifiTcpTransport(
    private val host: String = "192.168.0.10",
    private val port: Int = 35000
) : ObdTransport {

    override val transportType: TransportType = TransportType.WIFI_TCP
    override val deviceName: String = "Wi-Fi ELM327 ($host:$port)"

    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override val isConnected: Boolean
        get() = socket?.isConnected == true && socket?.isClosed == false

    override suspend fun connect() = withContext(Dispatchers.IO) {
        val sock = Socket()
        try {
            sock.connect(InetSocketAddress(host, port), 5_000)
            sock.soTimeout = 3_000
            socket = sock
            input = sock.getInputStream()
            output = sock.getOutputStream()
        } catch (e: IOException) {
            runCatching { sock.close() }
            throw TransportDisconnectedException("Wi-Fi TCP connect failed: ${e.message}")
        }
    }

    override suspend fun sendAndReceive(command: String, timeoutMs: Long): String = withContext(Dispatchers.IO) {
        val out = output ?: throw TransportDisconnectedException("Wi-Fi output closed")
        val inp = input ?: throw TransportDisconnectedException("Wi-Fi input closed")
        out.write((command.trim() + "\r").toByteArray(Charsets.US_ASCII))
        out.flush()

        withTimeout(timeoutMs) {
            val sb = StringBuilder()
            val buf = ByteArray(256)
            while (true) {
                val n = inp.read(buf)
                if (n < 0) throw TransportDisconnectedException("Wi-Fi stream closed")
                if (n > 0) {
                    sb.append(String(buf, 0, n, Charsets.US_ASCII))
                    if (sb.contains('>')) break
                }
            }
            sb.toString()
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }
}
