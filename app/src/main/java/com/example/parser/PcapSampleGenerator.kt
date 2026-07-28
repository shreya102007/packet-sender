package com.example.parser

import com.example.model.PcapFileInfo
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object PcapSampleGenerator {

    enum class SampleType(val title: String, val description: String, val packetCount: Int) {
        DNS_QUERIES(
            title = "DNS Queries Sample",
            description = "UDP Packets containing DNS queries for popular domains",
            packetCount = 5
        ),
        HTTP_REQUESTS(
            title = "HTTP Requests Sample",
            description = "TCP Packets containing HTTP GET requests with custom headers",
            packetCount = 4
        ),
        IOT_TELEMETRY(
            title = "IoT Sensor Telemetry",
            description = "UDP JSON streams representing sensor temperature/humidity readings",
            packetCount = 6
        )
    }

    fun generateSample(type: SampleType): PcapFileInfo {
        val bos = ByteArrayOutputStream()

        // 1. Write Global PCAP Header (24 bytes, Little Endian)
        val globalBuf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        globalBuf.putInt(0xD4C3B2A1.toInt()) // Magic
        globalBuf.putShort(2.toShort())      // Major 2
        globalBuf.putShort(4.toShort())      // Minor 4
        globalBuf.putInt(0)                  // GMT offset
        globalBuf.putInt(0)                  // Accuracy
        globalBuf.putInt(65535)              // Snaplen
        globalBuf.putInt(1)                  // LinkType 1 = Ethernet
        bos.write(globalBuf.array())

        val baseSec = System.currentTimeMillis() / 1000L

        val packetsData = when (type) {
            SampleType.DNS_QUERIES -> createDnsPackets()
            SampleType.HTTP_REQUESTS -> createHttpPackets()
            SampleType.IOT_TELEMETRY -> createIotPackets()
        }

        var timeOffsetSec = 0L
        for (pktPayload in packetsData) {
            val ethernetFrame = wrapInEthernetIpL4(
                isUdp = pktPayload.isUdp,
                srcIp = pktPayload.srcIp,
                dstIp = pktPayload.dstIp,
                srcPort = pktPayload.srcPort,
                dstPort = pktPayload.dstPort,
                payload = pktPayload.data
            )

            // Write Packet Header (16 bytes)
            val pktHeader = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            pktHeader.putInt((baseSec + timeOffsetSec).toInt()) // ts_sec
            pktHeader.putInt((timeOffsetSec * 125000L).toInt())  // ts_usec
            pktHeader.putInt(ethernetFrame.size)                 // incl_len
            pktHeader.putInt(ethernetFrame.size)                 // orig_len
            bos.write(pktHeader.array())
            bos.write(ethernetFrame)

            timeOffsetSec += 1L
        }

        val pcapBytes = bos.toByteArray()
        val stream = ByteArrayInputStream(pcapBytes)
        return PcapParser.parsePcapStream(stream, "${type.name.lowercase()}.pcap", pcapBytes.size.toLong())
    }

    private data class RawPayloadSpec(
        val isUdp: Boolean,
        val srcIp: String,
        val dstIp: String,
        val srcPort: Int,
        val dstPort: Int,
        val data: ByteArray
    )

    private fun createDnsPackets(): List<RawPayloadSpec> {
        val domains = listOf("google.com", "example.com", "github.com", "android.com", "openai.com")
        return domains.mapIndexed { idx, domain ->
            val payloadText = "DNS QUERY [ID: ${1000 + idx}] Type: A, Class: IN, QName: $domain"
            RawPayloadSpec(
                isUdp = true,
                srcIp = "192.168.1.105",
                dstIp = "8.8.8.8",
                srcPort = 53000 + idx,
                dstPort = 53,
                data = payloadText.toByteArray(Charsets.UTF_8)
            )
        }
    }

    private fun createHttpPackets(): List<RawPayloadSpec> {
        val paths = listOf("/api/v1/status", "/index.html", "/assets/logo.png", "/user/profile")
        return paths.mapIndexed { idx, path ->
            val httpText = "GET $path HTTP/1.1\r\nHost: api.example.com\r\nUser-Agent: PacketSender/1.0\r\nAccept: */*\r\n\r\n"
            RawPayloadSpec(
                isUdp = false, // TCP
                srcIp = "10.0.0.12",
                dstIp = "104.21.32.1",
                srcPort = 49152 + idx,
                dstPort = 80,
                data = httpText.toByteArray(Charsets.UTF_8)
            )
        }
    }

    private fun createIotPackets(): List<RawPayloadSpec> {
        val sensors = listOf("temp_01", "temp_02", "pressure_01", "humidity_01", "vibration_01", "power_01")
        return sensors.mapIndexed { idx, sensor ->
            val valNum = String.format("%.2f", 20.0 + idx * 3.14)
            val json = "{\"sensor_id\": \"$sensor\", \"value\": $valNum, \"timestamp\": ${1700000000 + idx * 5}, \"battery\": 98}"
            RawPayloadSpec(
                isUdp = true,
                srcIp = "192.168.0.50",
                dstIp = "192.168.0.255",
                srcPort = 9000,
                dstPort = 9000,
                data = json.toByteArray(Charsets.UTF_8)
            )
        }
    }

    /**
     * Helper to wrap raw application bytes in Ethernet + IPv4 + UDP/TCP headers
     */
    private fun wrapInEthernetIpL4(
        isUdp: Boolean,
        srcIp: String,
        dstIp: String,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val l4HeaderLen = if (isUdp) 8 else 20
        val ipHeaderLen = 20
        val ethHeaderLen = 14

        val totalLen = ethHeaderLen + ipHeaderLen + l4HeaderLen + payload.size
        val buf = ByteBuffer.allocate(totalLen)

        // 1. Ethernet Header
        buf.put(byteArrayOf(0x00, 0x11, 0x22, 0x33, 0x44, 0x55.toByte())) // Dst MAC
        buf.put(byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte())) // Src MAC
        buf.putShort(0x0800.toShort()) // IPv4 EtherType

        // 2. IPv4 Header
        val totalIpLen = ipHeaderLen + l4HeaderLen + payload.size
        buf.put(0x45.toByte()) // Ver=4, IHL=5
        buf.put(0x00.toByte()) // DSCP / ECN
        buf.putShort(totalIpLen.toShort()) // Total Length
        buf.putShort(0x1234.toShort()) // Identification
        buf.putShort(0x4000.toShort()) // Flags = Don't Fragment
        buf.put(64.toByte()) // TTL = 64
        buf.put(if (isUdp) 17.toByte() else 6.toByte()) // Protocol (17=UDP, 6=TCP)
        buf.putShort(0.toShort()) // Checksum placeholder

        // Src & Dst IP
        buf.put(parseIpToBytes(srcIp))
        buf.put(parseIpToBytes(dstIp))

        // 3. L4 Header (UDP / TCP)
        buf.putShort(srcPort.toShort())
        buf.putShort(dstPort.toShort())

        if (isUdp) {
            val udpLen = 8 + payload.size
            buf.putShort(udpLen.toShort())
            buf.putShort(0.toShort()) // Checksum
        } else {
            // TCP header (minimal 20 bytes)
            buf.putInt(100) // Seq
            buf.putInt(0)   // Ack
            buf.putShort(0x5018.toShort()) // Data Offset = 5 (20 bytes), Flags = PSH, ACK
            buf.putShort(64240.toShort()) // Window size
            buf.putShort(0.toShort()) // Checksum
            buf.putShort(0.toShort()) // Urgent pointer
        }

        // 4. Payload
        buf.put(payload)

        return buf.array()
    }

    private fun parseIpToBytes(ip: String): ByteArray {
        val parts = ip.split(".")
        val bytes = ByteArray(4)
        for (i in 0..3) {
            bytes[i] = (parts.getOrNull(i)?.toIntOrNull() ?: 0).toByte()
        }
        return bytes
    }
}
