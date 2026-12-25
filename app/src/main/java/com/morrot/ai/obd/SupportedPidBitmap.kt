package com.morrot.ai.obd

object SupportedPidBitmap {

    /**
     * Decodes a Mode 01 supported-PID response (e.g. 41 00 BE 3E B8 11).
     * [basePid] is 0x00, 0x20, 0x40, 0x60, 0x80, 0xA0, or 0xC0.
     * Returns the set of supported PIDs in (basePid + 1)..(basePid + 32).
     */
    fun decode(basePid: Int, dataBytes: List<Int>): Set<Int> {
        if (dataBytes.size < 4) return emptySet()
        val supported = linkedSetOf<Int>()
        for (byteIndex in 0 until 4) {
            val byteVal = dataBytes[byteIndex] and 0xFF
            for (bit in 7 downTo 0) {
                if ((byteVal and (1 shl bit)) != 0) {
                    val pidOffset = byteIndex * 8 + (8 - bit)
                    supported.add(basePid + pidOffset)
                }
            }
        }
        return supported
    }

    fun hasNextBlock(basePid: Int, supportedSet: Set<Int>): Boolean {
        return (basePid + 0x20) in supportedSet
    }
}
