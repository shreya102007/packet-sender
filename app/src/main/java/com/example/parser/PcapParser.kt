package com.example.parser

import com.example.model.NetworkProtocol
import com.example.model.PcapFileInfo
import com.example.model.PcapPacket
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object PcapParser {

    private const val MAGIC_MICRO_BE = 0xA1B2C3D4.toInt()
    private const val MAGIC_MICRO_LE = 0xD4C3B2A1.toInt()
    private const val MAGIC_NANO_BE  = 0xA1B23C4D.toInt()
    private const val MAGIC_NANO_LE  = 0x4D3CB2A1.toInt()

    /**
     * Parses a PCAP file input stream into a PcapFileInfo structure
     */
    fun parsePcapStream(inputStream: InputStream, fileName: String, fileSize: Long): PcapFileInfo {
        val globalHeaderBytes = ByteArray(24)
        val bytesRead = inputStream.readFully(globalHeaderBytes)
        if (bytesRead < 24) {
            throw IllegalArgumentException("Invalid PCAP file: Header is smaller than 24 bytes.")
        }

        val magicRaw = ByteBuffer.wrap(globalHeaderBytes, 0, 4).getInt()
        val byteOrder: ByteOrder = when (magicRaw) {
            MAGIC_MICRO_BE, MAGIC_NANO_BE -> ByteOrder.BIG_ENDIAN
            MAGIC_MICRO_LE, MAGIC_NANO_LE -> ByteOrder.LITTLE_ENDIAN
            else -> {
                // Try byte swapped magic check
                val swapped = Integer.reverseBytes(magicRaw)
                if (swapped == MAGIC_MICRO_BE || swapped == MAGIC_NANO_BE) {
                    ByteOrder.LITTLE_ENDIAN
                } else {
                    ByteOrder.BIG_ENDIAN
                }
            }
        }

        val headerBuffer = ByteBuffer.wrap(globalHeaderBytes).order(byteOrder)
        val magic = headerBuffer.getInt()
        val versionMajor = headerBuffer.getShort().toUShort().toInt()
        val versionMinor = headerBuffer.getShort().toUShort().toInt()
        val thisZone = headerBuffer.getInt()
        val sigFigs = headerBuffer.getInt()
        val snapLen = headerBuffer.getInt().toLong() and 0xFFFFFFFFL
        val linkType = headerBuffer.getInt().toLong() and 0xFFFFFFFFL

        val magicHex = String.format("0x%08X", magic)
        val linkTypeName = getLinkTypeName(linkType)

        val packets = mutableListOf<PcapPacket>()
        val packetHeaderBytes = ByteArray(16)
        var index = 1

        while (true) {
            val headerRead = inputStream.readFully(packetHeaderBytes)
            if (headerRead < 16) break

            val pktHeaderBuf = ByteBuffer.wrap(packetHeaderBytes).order(byteOrder)
            val tsSec = pktHeaderBuf.getInt().toLong() and 0xFFFFFFFFL
            val tsUsec = pktHeaderBuf.getInt().toLong() and 0xFFFFFFFFL
            val inclLen = pktHeaderBuf.getInt().toLong() and 0xFFFFFFFFL
            val origLen = pktHeaderBuf.getInt().toLong() and 0xFFFFFFFFL

            if (inclLen <= 0 || inclLen > 65535) {
                break // Corrupt packet or end of valid data
            }

            val frameBytes = ByteArray(inclLen.toInt())
            val dataRead = inputStream.readFully(frameBytes)
            if (dataRead < inclLen.toInt()) break

            val dissected = dissectPacket(linkType, frameBytes)

            val packet = PcapPacket(
                index = index++,
                timestampSeconds = tsSec,
                timestampMicros = tsUsec,
                capturedLength = inclLen.toInt(),
                originalLength = origLen.toInt(),
                rawFrameBytes = frameBytes,
                srcMac = dissected.srcMac,
                dstMac = dissected.dstMac,
                srcIp = dissected.srcIp,
                dstIp = dissected.dstIp,
                srcPort = dissected.srcPort,
                dstPort = dissected.dstPort,
                detectedProtocol = dissected.detectedProtocol,
                payloadBytes = dissected.payloadBytes
            )
            packets.add(packet)
        }

        return PcapFileInfo(
            fileName = fileName,
            fileSize = fileSize,
            magicNumberHex = magicHex,
            linkType = linkType,
            linkTypeName = linkTypeName,
            packets = packets
        )
    }

    private fun getLinkTypeName(linkType: Long): String {
        return when (linkType) {
            1L -> "Ethernet (DLT_EN10MB)"
            0L -> "BSD Loopback (DLT_NULL)"
            12L, 101L -> "Raw IP (DLT_RAW)"
            113L -> "Linux Cooked v1 (DLT_LINUX_SLL)"
            276L -> "Linux Cooked v2 (DLT_LINUX_SLL2)"
            105L -> "IEEE 802.11 Wireless"
            else -> "LinkType #$linkType"
        }
    }

    private data class DissectedInfo(
        val srcMac: String? = null,
        val dstMac: String? = null,
        val srcIp: String? = null,
        val dstIp: String? = null,
        val srcPort: Int? = null,
        val dstPort: Int? = null,
        val detectedProtocol: NetworkProtocol = NetworkProtocol.OTHER,
        val payloadBytes: ByteArray
    )

    private fun dissectPacket(linkType: Long, frame: ByteArray): DissectedInfo {
        var offset = 0
        var srcMac: String? = null
        var dstMac: String? = null

        // 1. Parse Link Layer
        when (linkType) {
            1L -> { // Ethernet DLT_EN10MB
                if (frame.size >= 14) {
                    dstMac = formatMac(frame, 0)
                    srcMac = formatMac(frame, 6)
                    val etherType = ((frame[12].toInt() and 0xFF) shl 8) or (frame[13].toInt() and 0xFF)
                    offset = 14
                    if (etherType == 0x8100) { // 802.1Q VLAN Tagged
                        if (frame.size >= 18) {
                            offset = 18
                        }
                    }
                }
            }
            113L -> offset = 16 // Linux Cooked v1 header size
            276L -> offset = 20 // Linux Cooked v2 header size
            0L -> offset = 4   // BSD Loopback
            12L, 101L -> offset = 0 // Raw IP
        }

        // 2. Parse IPv4 Header
        if (frame.size >= offset + 20) {
            val verIhl = frame[offset].toInt() and 0xFF
            val ipVersion = (verIhl shr 4) and 0x0F
            val ihlWords = verIhl and 0x0F

            if (ipVersion == 4 && ihlWords >= 5) {
                val ipHeaderLen = ihlWords * 4
                if (frame.size >= offset + ipHeaderLen) {
                    val protocolNum = frame[offset + 9].toInt() and 0xFF
                    val srcIpStr = formatIpV4(frame, offset + 12)
                    val dstIpStr = formatIpV4(frame, offset + 16)
                    val detectedProto = NetworkProtocol.fromIpProtocol(protocolNum)

                    val l4Offset = offset + ipHeaderLen

                    // 3. Parse L4 Header (UDP / TCP)
                    if (protocolNum == 17 && frame.size >= l4Offset + 8) { // UDP
                        val sPort = ((frame[l4Offset].toInt() and 0xFF) shl 8) or (frame[l4Offset + 1].toInt() and 0xFF)
                        val dPort = ((frame[l4Offset + 2].toInt() and 0xFF) shl 8) or (frame[l4Offset + 3].toInt() and 0xFF)
                        val payloadOffset = l4Offset + 8
                        val payload = if (frame.size > payloadOffset) {
                            frame.copyOfRange(payloadOffset, frame.size)
                        } else {
                            ByteArray(0)
                        }
                        return DissectedInfo(
                            srcMac = srcMac,
                            dstMac = dstMac,
                            srcIp = srcIpStr,
                            dstIp = dstIpStr,
                            srcPort = sPort,
                            dstPort = dPort,
                            detectedProtocol = NetworkProtocol.UDP,
                            payloadBytes = payload
                        )
                    } else if (protocolNum == 6 && frame.size >= l4Offset + 20) { // TCP
                        val sPort = ((frame[l4Offset].toInt() and 0xFF) shl 8) or (frame[l4Offset + 1].toInt() and 0xFF)
                        val dPort = ((frame[l4Offset + 2].toInt() and 0xFF) shl 8) or (frame[l4Offset + 3].toInt() and 0xFF)
                        val dataOffsetWords = (frame[l4Offset + 12].toInt() and 0xF0) shr 4
                        val tcpHeaderLen = (dataOffsetWords * 4).coerceAtLeast(20)
                        val payloadOffset = l4Offset + tcpHeaderLen
                        val payload = if (frame.size > payloadOffset) {
                            frame.copyOfRange(payloadOffset, frame.size)
                        } else {
                            ByteArray(0)
                        }
                        return DissectedInfo(
                            srcMac = srcMac,
                            dstMac = dstMac,
                            srcIp = srcIpStr,
                            dstIp = dstIpStr,
                            srcPort = sPort,
                            dstPort = dPort,
                            detectedProtocol = NetworkProtocol.TCP,
                            payloadBytes = payload
                        )
                    } else {
                        // Other IP protocol (e.g. ICMP)
                        val payload = if (frame.size > l4Offset) {
                            frame.copyOfRange(l4Offset, frame.size)
                        } else ByteArray(0)

                        return DissectedInfo(
                            srcMac = srcMac,
                            dstMac = dstMac,
                            srcIp = srcIpStr,
                            dstIp = dstIpStr,
                            detectedProtocol = detectedProto,
                            payloadBytes = payload
                        )
                    }
                }
            }
        }

        // Fallback: Return frame bytes directly if not dissectable
        val fallbackPayload = if (frame.size > offset) frame.copyOfRange(offset, frame.size) else frame
        return DissectedInfo(
            srcMac = srcMac,
            dstMac = dstMac,
            detectedProtocol = NetworkProtocol.OTHER,
            payloadBytes = fallbackPayload
        )
    }

    private fun formatMac(bytes: ByteArray, offset: Int): String {
        return String.format(
            "%02X:%02X:%02X:%02X:%02X:%02X",
            bytes[offset], bytes[offset + 1], bytes[offset + 2],
            bytes[offset + 3], bytes[offset + 4], bytes[offset + 5]
        )
    }

    private fun formatIpV4(bytes: ByteArray, offset: Int): String {
        return "${bytes[offset].toInt() and 0xFF}.${bytes[offset + 1].toInt() and 0xFF}.${bytes[offset + 2].toInt() and 0xFF}.${bytes[offset + 3].toInt() and 0xFF}"
    }

    private fun InputStream.readFully(buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val count = read(buffer, total, buffer.size - total)
            if (count < 0) break
            total += count
        }
        return total
    }
}
