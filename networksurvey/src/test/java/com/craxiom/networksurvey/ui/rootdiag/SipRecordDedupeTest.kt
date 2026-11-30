package com.craxiom.networksurvey.ui.rootdiag

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 列表层 SIP 跨源去重：logcat 摘要先到、抓包后到（以及反过来）都必须只留一行完整记录。
 */
class SipRecordDedupeTest {

    private fun list(vararg entries: Pair<String, String>) =
        entries.map { SipRecordIdentity(it.first, it.second) }

    @Test
    fun `first record appends`() {
        assertEquals(SipRecordDedupe.APPEND, SipRecordDedupe.action(emptyList(), SipRecordIdentity("logcat", "a1b2c3d4")))
    }

    @Test
    fun `pcap replaces earlier logcat summary at its position`() {
        val existing = list("status" to "", "logcat" to "a1b2c3d4", "rrc" to "")
        assertEquals(1, SipRecordDedupe.action(existing, SipRecordIdentity("pcap", "a1b2c3d4")))
    }

    @Test
    fun `pcap appends when no summary matches`() {
        val existing = list("logcat" to "11111111")
        assertEquals(SipRecordDedupe.APPEND, SipRecordDedupe.action(existing, SipRecordIdentity("pcap", "22222222")))
    }

    @Test
    fun `summary after full record is dropped`() {
        val existing = list("pcap" to "a1b2c3d4")
        assertEquals(SipRecordDedupe.DROP, SipRecordDedupe.action(existing, SipRecordIdentity("logcat", "a1b2c3d4")))
    }

    @Test
    fun `different messages are kept`() {
        val existing = list("pcap" to "a1b2c3d4")
        assertEquals(SipRecordDedupe.APPEND, SipRecordDedupe.action(existing, SipRecordIdentity("pcap", "deadbeef")))
        assertEquals(SipRecordDedupe.APPEND, SipRecordDedupe.action(existing, SipRecordIdentity("logcat", "deadbeef")))
    }

    @Test
    fun `records without a key are never merged`() {
        val existing = list("logcat" to "")
        assertEquals(SipRecordDedupe.APPEND, SipRecordDedupe.action(existing, SipRecordIdentity("pcap", "")))
        assertEquals(SipRecordDedupe.APPEND, SipRecordDedupe.action(existing, SipRecordIdentity("logcat", "")))
    }

    @Test
    fun `only the first matching summary is replaced`() {
        val existing = list("logcat" to "aaaa", "logcat" to "aaaa")
        assertEquals(0, SipRecordDedupe.action(existing, SipRecordIdentity("pcap", "aaaa")))
    }
}
