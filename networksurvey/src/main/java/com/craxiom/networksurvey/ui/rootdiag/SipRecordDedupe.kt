package com.craxiom.networksurvey.ui.rootdiag

/**
 * SIP 记录跨源去重（纯逻辑，可单测）。
 *
 * 同一个 SIP 消息可能来自两条通路：
 *  - 抓包（`src = pcap`）：完整报文，带 `sip_key`；
 *  - Samsung logcat 摘要（`src = logcat`）：只有请求行/CSeq，同样带 `sip_key`。
 *
 * 到达顺序不确定：logcat 通常早十几毫秒，抓包随后。因此列表层的规则是：
 *  - 抓包记录到达时，若列表里已有同 key 的 logcat 摘要，**原位替换**；
 *  - logcat 摘要到达时，若列表里已有同 key 的抓包记录，**丢弃摘要**；
 *  - key 缺失（旧日志/未知来源）一律按新记录追加，不做猜测。
 */
internal data class SipRecordIdentity(val source: String, val key: String)

internal object SipRecordDedupe {
    const val APPEND = -1
    const val DROP = -2

    /**
     * @return [APPEND] 追加；[DROP] 丢弃；>= 0 表示用新记录替换该下标的旧记录。
     */
    fun action(existing: List<SipRecordIdentity>, incoming: SipRecordIdentity): Int {
        if (incoming.key.isBlank()) return APPEND
        if (incoming.source == "pcap") {
            val index = existing.indexOfFirst { it.key == incoming.key && it.source == "logcat" }
            return if (index >= 0) index else APPEND
        }
        if (existing.any { it.key == incoming.key && it.source == "pcap" }) return DROP
        return APPEND
    }
}
