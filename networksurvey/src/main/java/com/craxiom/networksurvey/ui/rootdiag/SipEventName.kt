package com.craxiom.networksurvey.ui.rootdiag

import org.json.JSONObject

/**
 * L3 signaling event names for SIP records, in the naming used by the
 * mainstream drive-test tools (walktour's `IMS_SIP_*` message table, Cellular-Pro
 * and NSG event names): a request is `IMS_SIP_<METHOD>->Request` and a response
 * is `IMS_SIP_<METHOD>-><Outcome>`, so a transaction reads as one progression
 * down the list (INVITE->Request, INVITE->Trying, INVITE->Ringing, INVITE->OK).
 *
 * The transaction method comes from the record's `method` field and falls back
 * to the method a response echoes in its `cseq` header. Outcomes follow the
 * walktour vocabulary (Trying / Ringing / OK / Unauthorized / Forbidden /
 * Server Internal Error ...); anything without a canonical name keeps the
 * reason phrase, and a bare code degrades to `Status <code>`.
 */
internal object SipEventName {
    fun eventName(data: JSONObject): String = eventName(
        method = data.optString("method"),
        cseq = data.optString("cseq"),
        status = data.optInt("status", -1),
        reason = data.optString("reason"),
    )

    fun eventName(method: String, cseq: String, status: Int, reason: String): String {
        val m = method.trim().uppercase().ifBlank { cseqMethod(cseq) }
        if (m.isEmpty()) return "IMS SIP"
        return if (status < 0) "IMS_SIP_$m->Request"
        else "IMS_SIP_$m->${outcome(status, reason)}"
    }

    private fun cseqMethod(cseq: String): String =
        cseq.trim().substringAfterLast(' ').trim().uppercase().ifBlank { "" }

    private fun outcome(code: Int, reason: String): String =
        OUTCOMES[code] ?: reason.trim().ifBlank { "Status $code" }

    private val OUTCOMES = mapOf(
        100 to "Trying", 180 to "Ringing", 181 to "Call Is Being Forwarded", 182 to "Queued",
        183 to "Session Progress",
        200 to "OK", 202 to "Accepted",
        300 to "Multiple Choices", 301 to "Moved Permanently", 302 to "Moved Temporarily",
        305 to "Use Proxy", 380 to "Alternative Service",
        401 to "Unauthorized", 402 to "Payment Required", 403 to "Forbidden",
        404 to "Not Found", 405 to "Method Not Allowed", 406 to "Not Acceptable",
        407 to "Proxy Authentication Required", 408 to "Request Timeout", 410 to "Gone",
        413 to "Request Entity Too Large", 414 to "Request-URI Too Long",
        415 to "Unsupported Media Type", 416 to "Unsupported-URI Scheme",
        420 to "Bad Extension", 421 to "Extension Required", 422 to "Segmentation Required",
        423 to "Interval Too Brief", 428 to "Provide Integrity Protection",
        429 to "Provide Refresher Extension", 436 to "Bad Identity-Info",
        437 to "Unsupported Certificate", 438 to "Invalid-Identity-Info",
        480 to "Temporarily Unavailable", 481 to "Call/Transaction Does Not Exist",
        482 to "Loop Detected", 483 to "Too Many Hops", 484 to "Address Incomplete",
        485 to "Ambiguous", 486 to "Busy Here", 487 to "Request Terminated",
        488 to "Not Acceptable Here", 491 to "Request Pending", 493 to "Undecipherable",
        500 to "Server Internal Error", 501 to "Not Implemented", 502 to "Bad Gateway",
        503 to "Service Unavailable", 504 to "Server Time-out", 505 to "Version Not Supported",
        513 to "Message Too Large", 580 to "Precondition Failure",
        600 to "Busy Everywhere", 603 to "Decline", 604 to "Does Not Exist Anywhere",
        606 to "Not Acceptable",
    )
}
