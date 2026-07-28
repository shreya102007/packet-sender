package com.example.model

/**
 * Supported L4 / Network Protocols
 */
enum class NetworkProtocol(val displayName: String) {
    UDP("UDP"),
    TCP("TCP"),
    ICMP("ICMP"),
    OTHER("RAW / OTHER");

    companion object {
        fun fromIpProtocol(protoNumber: Int): NetworkProtocol {
            return when (protoNumber) {
                1 -> ICMP
                6 -> TCP
                17 -> UDP
                else -> OTHER
            }
        }
    }
}

/**
 * Represents a parsed packet from a PCAP file.
 */
data class PcapPacket(
    val index: Int,
    val timestampSeconds: Long,
    val timestampMicros: Long,
    val capturedLength: Int,
    val originalLength: Int,
    val rawFrameBytes: ByteArray,
    // Dissected header info (if applicable)
    val srcMac: String? = null,
    val dstMac: String? = null,
    val srcIp: String? = null,
    val dstIp: String? = null,
    val srcPort: Int? = null,
    val dstPort: Int? = null,
    val detectedProtocol: NetworkProtocol = NetworkProtocol.OTHER,
    val payloadBytes: ByteArray = rawFrameBytes
) {
    /**
     * Relative time string from start of capture
     */
    fun formattedTimeOffset(firstPacketTimeMicros: Long): String {
        val currentMicros = timestampSeconds * 1_000_000L + timestampMicros
        val diffMicros = (currentMicros - firstPacketTimeMicros).coerceAtLeast(0)
        val seconds = diffMicros / 1_000_000.0
        return String.format("%.6f s", seconds)
    }

    /**
     * Payload preview text snippet
     */
    fun payloadPreviewSnippet(maxLength: Int = 32): String {
        val printable = payloadBytes.take(maxLength).map { b ->
            val c = b.toInt().toChar()
            if (c in ' '..'~') c else '.'
        }.joinToString("")
        return if (payloadBytes.size > maxLength) "$printable..." else printable
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as PcapPacket
        return index == other.index && rawFrameBytes.contentEquals(other.rawFrameBytes)
    }

    override fun hashCode(): Int {
        var result = index
        result = 31 * result + rawFrameBytes.contentHashCode()
        return result
    }
}

/**
 * Represents a parsed PCAP file session
 */
data class PcapFileInfo(
    val fileName: String,
    val fileSize: Long,
    val magicNumberHex: String,
    val linkType: Long,
    val linkTypeName: String,
    val packets: List<PcapPacket>
) {
    val totalPackets: Int get() = packets.size
    val totalBytes: Long get() = packets.sumOf { it.capturedLength.toLong() }
    val firstPacketMicros: Long get() = if (packets.isNotEmpty()) {
        packets[0].timestampSeconds * 1_000_000L + packets[0].timestampMicros
    } else 0L
}
