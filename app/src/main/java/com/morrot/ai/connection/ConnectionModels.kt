package com.morrot.ai.connection

enum class TransportType(val displayNameTh: String, val displayNameEn: String) {
    DEMO("โหมดจำลอง (Demo)", "Demo Simulator"),
    BLUETOOTH_CLASSIC("Bluetooth Classic (SPP)", "Bluetooth Classic (SPP)"),
    BLE_GATT("Bluetooth Low Energy (BLE)", "Bluetooth Low Energy (BLE)"),
    WIFI_TCP("Wi-Fi OBD-II (TCP)", "Wi-Fi OBD-II (TCP)"),
    USB_SERIAL("USB Serial", "USB Serial"),
    ESP32_GATEWAY("ESP32 Gateway", "ESP32 Gateway")
}

enum class ObdProtocol(val atCode: String, val labelTh: String, val labelEn: String) {
    AUTO("0", "อัตโนมัติ (ATSP0)", "Auto Detect (ATSP0)"),
    SAE_J1850_PWM("1", "SAE J1850 PWM", "SAE J1850 PWM"),
    SAE_J1850_VPW("2", "SAE J1850 VPW", "SAE J1850 VPW"),
    ISO_9141_2("3", "ISO 9141-2", "ISO 9141-2"),
    ISO_14230_KWP_5BAUD("4", "ISO 14230-4 KWP (5-baud)", "ISO 14230-4 KWP (5-baud)"),
    ISO_14230_KWP_FAST("5", "ISO 14230-4 KWP (Fast)", "ISO 14230-4 KWP (Fast)"),
    ISO_15765_CAN_11_500("6", "ISO 15765-4 CAN (11-bit 500k)", "ISO 15765-4 CAN (11-bit 500k)"),
    ISO_15765_CAN_29_500("7", "ISO 15765-4 CAN (29-bit 500k)", "ISO 15765-4 CAN (29-bit 500k)"),
    ISO_15765_CAN_11_250("8", "ISO 15765-4 CAN (11-bit 250k)", "ISO 15765-4 CAN (11-bit 250k)"),
    ISO_15765_CAN_29_250("9", "ISO 15765-4 CAN (29-bit 250k)", "ISO 15765-4 CAN (29-bit 250k)")
}

enum class ConnectionQuality(val labelTh: String, val labelEn: String) {
    EXCELLENT("ดีเยี่ยม", "Excellent"),
    GOOD("ดี", "Good"),
    FAIR("พอใช้", "Fair"),
    POOR("อ่อน / มีสัญญาณรบกวน", "Poor"),
    UNKNOWN("ไม่ทราบ", "Unknown")
}

data class AdapterInfo(
    val deviceName: String,
    val transportType: TransportType,
    val firmwareVersion: String,
    val protocol: ObdProtocol,
    val adapterSupplyVoltage: Double? = null,
    val isSimulated: Boolean = false
)

data class DiscoveredObdDevice(
    val name: String,
    val address: String,
    val transportType: TransportType,
    val rssi: Int? = null,
    val isPaired: Boolean = false
)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(
        val transportType: TransportType,
        val deviceName: String
    ) : ConnectionState

    data class Initializing(
        val stepDescriptionTh: String,
        val stepDescriptionEn: String
    ) : ConnectionState

    data class Connected(
        val adapterInfo: AdapterInfo,
        val quality: ConnectionQuality,
        val avgLatencyMs: Long
    ) : ConnectionState

    data class Reconnecting(
        val attempt: Int,
        val maxAttempts: Int,
        val reason: String
    ) : ConnectionState

    data class Error(
        val messageTh: String,
        val messageEn: String,
        val recoverable: Boolean = true
    ) : ConnectionState
}
