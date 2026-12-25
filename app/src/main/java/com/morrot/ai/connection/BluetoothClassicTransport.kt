package com.morrot.ai.connection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class BluetoothClassicTransport(
    private val device: BluetoothDevice,
    private val adapter: BluetoothAdapter? = null
) : ObdTransport {

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    override val transportType: TransportType = TransportType.BLUETOOTH_CLASSIC

    @SuppressLint("MissingPermission")
    override val deviceName: String = runCatching { device.name }.getOrNull() ?: device.address

    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override val isConnected: Boolean
        get() = socket?.isConnected == true

    @SuppressLint("MissingPermission")
    override suspend fun connect() = withContext(Dispatchers.IO) {
        runCatching { adapter?.cancelDiscovery() }
        val sppSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
        try {
            sppSocket.connect()
            socket = sppSocket
            input = sppSocket.inputStream
            output = sppSocket.outputStream
        } catch (e: IOException) {
            runCatching { sppSocket.close() }
            throw TransportDisconnectedException("SPP connect failed: ${e.message}")
        }
    }

    override suspend fun sendAndReceive(command: String, timeoutMs: Long): String = withContext(Dispatchers.IO) {
        val out = output ?: throw TransportDisconnectedException("SPP output stream closed")
        val inp = input ?: throw TransportDisconnectedException("SPP input stream closed")

        val payload = (command.trim() + "\r").toByteArray(Charsets.US_ASCII)
        try {
            out.write(payload)
            out.flush()
        } catch (e: IOException) {
            throw TransportDisconnectedException("SPP write failed: ${e.message}")
        }

        withTimeout(timeoutMs) {
            val sb = StringBuilder()
            val buffer = ByteArray(256)
            while (true) {
                val read = try {
                    inp.read(buffer)
                } catch (e: IOException) {
                    throw TransportDisconnectedException("SPP read failed: ${e.message}")
                }
                if (read < 0) {
                    throw TransportDisconnectedException("SPP stream EOF")
                }
                if (read > 0) {
                    val chunk = String(buffer, 0, read, Charsets.US_ASCII)
                    sb.append(chunk)
                    if (sb.contains('>')) {
                        break
                    }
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
