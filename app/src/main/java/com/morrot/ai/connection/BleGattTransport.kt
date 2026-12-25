package com.morrot.ai.connection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

class BleGattTransport(
    private val context: Context,
    private val device: BluetoothDevice
) : ObdTransport {

    data class BleProfile(
        val serviceUuid: UUID,
        val writeUuid: UUID,
        val notifyUuid: UUID
    )

    companion object {
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        // Standard documented vendor GATT profiles for ELM327 BLE & ESP32 UART adapters
        val KNOWN_PROFILES = listOf(
            // Veepeak / generic FFF0 ELM327 BLE
            BleProfile(
                UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
                UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb"),
                UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb")
            ),
            // Vgate / iCar 18F0 profile
            BleProfile(
                UUID.fromString("000018f0-0000-1000-8000-00805f9b34fb"),
                UUID.fromString("00002af1-0000-1000-8000-00805f9b34fb"),
                UUID.fromString("00002af0-0000-1000-8000-00805f9b34fb")
            ),
            // HM-10 / FFE0 single characteristic
            BleProfile(
                UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"),
                UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb"),
                UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb")
            ),
            // Nordic UART Service (used by ESP32 BLE Gateway & modern BLE adapters)
            BleProfile(
                UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"),
                UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e"),
                UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")
            )
        )
    }

    override val transportType: TransportType = TransportType.BLE_GATT

    @SuppressLint("MissingPermission")
    override val deviceName: String = runCatching { device.name }.getOrNull() ?: device.address

    @Volatile
    override var isConnected: Boolean = false
        private set

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var notifyChar: BluetoothGattCharacteristic? = null

    private var connectDeferred: CompletableDeferred<Unit>? = null
    private var responseDeferred: CompletableDeferred<String>? = null
    private val responseBuffer = StringBuilder()
    private val ioMutex = Mutex()

    private val callback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                isConnected = false
                connectDeferred?.completeExceptionally(TransportDisconnectedException("BLE disconnected (status=$status)"))
                responseDeferred?.completeExceptionally(TransportDisconnectedException("BLE disconnected"))
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                connectDeferred?.completeExceptionally(TransportDisconnectedException("Service discovery failed: $status"))
                return
            }

            for (profile in KNOWN_PROFILES) {
                val svc = g.getService(profile.serviceUuid) ?: continue
                val wc = svc.getCharacteristic(profile.writeUuid)
                val nc = svc.getCharacteristic(profile.notifyUuid)
                if (wc != null && nc != null) {
                    writeChar = wc
                    notifyChar = nc
                    g.setCharacteristicNotification(nc, true)
                    val cccd = nc.getDescriptor(CCCD_UUID)
                    if (cccd != null) {
                        @Suppress("DEPRECATION")
                        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(cccd)
                    } else {
                        isConnected = true
                        connectDeferred?.complete(Unit)
                    }
                    return
                }
            }
            connectDeferred?.completeExceptionally(
                TransportDisconnectedException("No compatible ELM327/ESP32 BLE GATT service found")
            )
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (descriptor.uuid == CCCD_UUID) {
                isConnected = true
                connectDeferred?.complete(Unit)
            }
        }

        @Deprecated("Deprecated in API 33, kept for minSdk 26 compatibility")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            appendChunk(bytes)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            appendChunk(value)
        }

        private fun appendChunk(bytes: ByteArray) {
            val text = String(bytes, Charsets.US_ASCII)
            synchronized(responseBuffer) {
                responseBuffer.append(text)
                if (responseBuffer.contains('>')) {
                    val full = responseBuffer.toString()
                    responseBuffer.clear()
                    responseDeferred?.complete(full)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun connect() = withContext(Dispatchers.Main) {
        val deferred = CompletableDeferred<Unit>()
        connectDeferred = deferred
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        withTimeout(12_000L) {
            deferred.await()
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendAndReceive(command: String, timeoutMs: Long): String = ioMutex.withLock {
        val g = gatt ?: throw TransportDisconnectedException("BLE GATT not connected")
        val wc = writeChar ?: throw TransportDisconnectedException("BLE write characteristic missing")
        if (!isConnected) throw TransportDisconnectedException("BLE not connected")

        synchronized(responseBuffer) { responseBuffer.clear() }
        val deferred = CompletableDeferred<String>()
        responseDeferred = deferred

        val bytes = (command.trim() + "\r").toByteArray(Charsets.US_ASCII)
        @Suppress("DEPRECATION")
        wc.value = bytes
        @Suppress("DEPRECATION")
        val wrote = g.writeCharacteristic(wc)
        if (!wrote) {
            throw TransportDisconnectedException("BLE writeCharacteristic returned false")
        }

        withTimeout(timeoutMs) {
            deferred.await()
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun disconnect() {
        isConnected = false
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        writeChar = null
        notifyChar = null
    }
}
