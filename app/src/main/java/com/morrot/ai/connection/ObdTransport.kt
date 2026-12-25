package com.morrot.ai.connection

interface ObdTransport {
    val transportType: TransportType
    val deviceName: String
    val isConnected: Boolean

    suspend fun connect()
    suspend fun sendAndReceive(command: String, timeoutMs: Long = 3_000L): String
    suspend fun disconnect()
}

class TransportDisconnectedException(message: String) : Exception(message)
class TransportTimeoutException(message: String) : Exception(message)
