package com.example

import com.example.parser.PcapSampleGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcapParserTest {

    @Test
    fun testSampleDnsPcapGenerationAndParsing() {
        val pcapInfo = PcapSampleGenerator.generateSample(PcapSampleGenerator.SampleType.DNS_QUERIES)

        assertNotNull(pcapInfo)
        assertEquals(5, pcapInfo.totalPackets)
        assertTrue(pcapInfo.totalBytes > 0)
        assertEquals("Ethernet (DLT_EN10MB)", pcapInfo.linkTypeName)

        val firstPkt = pcapInfo.packets[0]
        assertEquals(1, firstPkt.index)
        assertEquals("192.168.1.105", firstPkt.srcIp)
        assertEquals("8.8.8.8", firstPkt.dstIp)
        assertEquals(53, firstPkt.dstPort)
    }

    @Test
    fun testSampleHttpPcapGenerationAndParsing() {
        val pcapInfo = PcapSampleGenerator.generateSample(PcapSampleGenerator.SampleType.HTTP_REQUESTS)

        assertNotNull(pcapInfo)
        assertEquals(4, pcapInfo.totalPackets)
        val firstPkt = pcapInfo.packets[0]
        assertEquals("10.0.0.12", firstPkt.srcIp)
        assertEquals("104.21.32.1", firstPkt.dstIp)
        assertEquals(80, firstPkt.dstPort)
    }
}
