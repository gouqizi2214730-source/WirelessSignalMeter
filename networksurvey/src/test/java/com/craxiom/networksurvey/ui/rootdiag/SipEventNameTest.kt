package com.craxiom.networksurvey.ui.rootdiag

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * L3 事件命名（对标 walktour / Cellular-Pro / NSG 的 IMS_SIP_* 消息表）：
 * 请求 `IMS_SIP_<METHOD>->Request`，响应 `IMS_SIP_<METHOD>-><Outcome>`，
 * 事务方法优先取 `method`，缺失时回退到响应 CSeq 回显的方法。
 */
class SipEventNameTest {

    @Test
    fun requestUsesMethodRole() {
        assertEquals("IMS_SIP_INVITE->Request", SipEventName.eventName("INVITE", "", -1, ""))
        assertEquals("IMS_SIP_REGISTER->Request", SipEventName.eventName("REGISTER", "", -1, ""))
        assertEquals("IMS_SIP_BYE->Request", SipEventName.eventName("BYE", "", -1, ""))
    }

    @Test
    fun requestFallsBackToCseqMethod() {
        assertEquals("IMS_SIP_PRACK->Request", SipEventName.eventName("", "PRACK", -1, ""))
        assertEquals("IMS_SIP_UPDATE->Request", SipEventName.eventName("", "UPDATE", -1, ""))
    }

    @Test
    fun responseDerivesTransactionFromCseq() {
        assertEquals("IMS_SIP_INVITE->OK", SipEventName.eventName("", "INVITE", 200, "OK"))
        assertEquals("IMS_SIP_REGISTER->OK", SipEventName.eventName("", "REGISTER", 200, "OK"))
    }

    @Test
    fun walktourOutcomeVocabulary() {
        assertEquals("IMS_SIP_INVITE->Trying", SipEventName.eventName("", "INVITE", 100, "Trying"))
        assertEquals("IMS_SIP_INVITE->Ringing", SipEventName.eventName("", "INVITE", 180, "Ringing"))
        assertEquals("IMS_SIP_INVITE->Session Progress", SipEventName.eventName("", "INVITE", 183, "Session Progress"))
        assertEquals("IMS_SIP_REGISTER->Unauthorized", SipEventName.eventName("", "REGISTER", 401, "Unauthorized"))
        assertEquals("IMS_SIP_INVITE->Forbidden", SipEventName.eventName("", "INVITE", 403, "Forbidden"))
        assertEquals("IMS_SIP_INVITE->Server Internal Error", SipEventName.eventName("", "INVITE", 500, "Server Internal Error"))
        assertEquals("IMS_SIP_INVITE->Service Unavailable", SipEventName.eventName("", "INVITE", 503, "Service Unavailable"))
    }

    @Test
    fun unknownCodeKeepsReasonPhrase() {
        assertEquals("IMS_SIP_MESSAGE->Accepted", SipEventName.eventName("", "MESSAGE", 202, "Accepted"))
        assertEquals("IMS_SIP_INVITE->Weird Thing", SipEventName.eventName("", "INVITE", 419, "Weird Thing"))
    }

    @Test
    fun unknownCodeWithoutReasonDegradesToStatus() {
        assertEquals("IMS_SIP_OPTIONS->Status 999", SipEventName.eventName("", "OPTIONS", 999, ""))
    }

    @Test
    fun methodIsUppercased() {
        assertEquals("IMS_SIP_INVITE->Request", SipEventName.eventName("invite", "", -1, ""))
        assertEquals("IMS_SIP_INVITE->OK", SipEventName.eventName("", "Invite", 200, "OK"))
    }

    @Test
    fun fullCseqFormStillParses() {
        assertEquals("IMS_SIP_INVITE->OK", SipEventName.eventName("", "1 INVITE", 200, "OK"))
    }

    @Test
    fun undeducibleRecordFallsBackToProtocolName() {
        assertEquals("IMS SIP", SipEventName.eventName("", "", -1, ""))
        assertEquals("IMS SIP", SipEventName.eventName(" ", "  ", -1, ""))
    }
}
