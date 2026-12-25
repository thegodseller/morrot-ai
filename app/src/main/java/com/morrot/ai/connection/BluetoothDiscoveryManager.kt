package com.morrot.ai.connection

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class BluetoothDiscoveryManager(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    fun hasAllPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<DiscoveredObdDevice> {
        if (!hasAllPermissions()) return emptyList()
        val bt = adapter ?: return emptyList()
        return bt.bondedDevices.orEmpty().map { device ->
            val type = if (device.type == BluetoothDevice.DEVICE_TYPE_LE) {
                TransportType.BLE_GATT
            } else {
                TransportType.BLUETOOTH_CLASSIC
            }
            DiscoveredObdDevice(
                name = device.name ?: "Unknown (${device.address})",
                address = device.address,
                transportType = type,
                isPaired = true
            )
        }.sortedByDescending {
            val n = it.name.uppercase()
            n.contains("OBD") || n.contains("ELM") || n.contains("MORROT") || n.contains("ESP32") || n.contains("VEEPEAK") || n.contains("VGATE")
        }
    }

    @SuppressLint("MissingPermission")
    fun findBluetoothDevice(address: String): BluetoothDevice? {
        if (!hasAllPermissions()) return null
        return runCatching { adapter?.getRemoteDevice(address) }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    fun scanBleDevices(): Flow<DiscoveredObdDevice> = callbackFlow {
        val scanner = adapter?.bluetoothLeScanner
        if (!hasAllPermissions() || scanner == null) {
            close()
            return@callbackFlow
        }
        val seen = mutableSetOf<String>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val name = dev.name ?: result.scanRecord?.deviceName ?: return
                if (seen.add(dev.address)) {
                    val transport = if (name.contains("ESP32", true) || name.contains("MorRot", true)) {
                        TransportType.ESP32_GATEWAY
                    } else {
                        TransportType.BLE_GATT
                    }
                    trySend(
                        DiscoveredObdDevice(
                            name = name,
                            address = dev.address,
                            transportType = transport,
                            rssi = result.rssi,
                            isPaired = dev.bondState == BluetoothDevice.BOND_BONDED
                        )
                    )
                }
            }
        }
        scanner.startScan(callback)
        awaitClose {
            runCatching { scanner.stopScan(callback) }
        }
    }
}
