/*
 * Host tests for the SIP sniffing helpers: IPv4/IPv6 header walk, UDP
 * extraction, TCP reassembly by Content-Length and the SIP first-line test.
 * The packet bytes are built here from the protocol layouts; the reassembly
 * cases replay the exact segmentation patterns seen on IMS bearers.
 */
#include "../../main/cpp/sip_sniff.h"

#include <stddef.h>

#ifdef B193_HOST_WINDOWS
int _fltused = 0;
#else
#include <stdio.h>
#endif

#define CHECK(cond) do { if (!(cond)) return __LINE__; } while (0)

/* --- captured SIP callbacks ------------------------------------------- */
struct seen {
    char text[2][512];
    int len[2];
    int ul[2];
    int count;
};

static void capture(const char *text, int len, int ul, void *ctx) {
    struct seen *s = (struct seen *)ctx;
    if (s->count < 2) {
        int take = len < 511 ? len : 511;
        memcpy(s->text[s->count], text, (size_t)take);
        s->text[s->count][take] = 0;
        s->len[s->count] = len;
        s->ul[s->count] = ul;
    }
    s->count++;
}

/* --- packet builders -------------------------------------------------- */
static int make_ipv4_udp(uint8_t *out, const uint8_t src[4], const uint8_t dst[4],
                         int sport, int dport, const char *payload, int plen) {
    int l4len = 8 + plen, total = 20 + l4len;
    memset(out, 0, (size_t)total);
    out[0] = 0x45;
    out[2] = (uint8_t)(total >> 8); out[3] = (uint8_t)total;
    out[8] = 64;
    out[9] = 17;
    memcpy(out + 12, src, 4);
    memcpy(out + 16, dst, 4);
    out[20] = (uint8_t)(sport >> 8); out[21] = (uint8_t)sport;
    out[22] = (uint8_t)(dport >> 8); out[23] = (uint8_t)dport;
    out[24] = (uint8_t)(l4len >> 8); out[25] = (uint8_t)l4len;
    memcpy(out + 28, payload, (size_t)plen);
    return total;
}

static int make_ipv4_tcp(uint8_t *out, const uint8_t src[4], const uint8_t dst[4],
                         int sport, int dport, const char *payload, int plen) {
    int l4len = 20 + plen, total = 20 + l4len;
    memset(out, 0, (size_t)total);
    out[0] = 0x45;
    out[2] = (uint8_t)(total >> 8); out[3] = (uint8_t)total;
    out[9] = 6;
    memcpy(out + 12, src, 4);
    memcpy(out + 16, dst, 4);
    out[20] = (uint8_t)(sport >> 8); out[21] = (uint8_t)sport;
    out[22] = (uint8_t)(dport >> 8); out[23] = (uint8_t)dport;
    out[32] = 0x50; /* data offset 5 words */
    memcpy(out + 40, payload, (size_t)plen);
    return total;
}

static int make_ipv6_udp(uint8_t *out, const uint8_t src[16], const uint8_t dst[16],
                         int sport, int dport, const char *payload, int plen) {
    int l4len = 8 + plen, pl = l4len, total = 40 + pl;
    memset(out, 0, (size_t)total);
    out[0] = 0x60;
    out[4] = (uint8_t)(pl >> 8); out[5] = (uint8_t)pl;
    out[6] = 17;
    out[7] = 64;
    memcpy(out + 8, src, 16);
    memcpy(out + 24, dst, 16);
    out[40] = (uint8_t)(sport >> 8); out[41] = (uint8_t)sport;
    out[42] = (uint8_t)(dport >> 8); out[43] = (uint8_t)dport;
    out[44] = (uint8_t)(l4len >> 8); out[45] = (uint8_t)l4len;
    memcpy(out + 48, payload, (size_t)plen);
    return total;
}

/* --- cases ------------------------------------------------------------ */
static int test_is_sip(void) {
    CHECK(sip_sniff_is_sip("INVITE sip:+8613800000000@ims.example.com SIP/2.0\r\n", 48));
    CHECK(sip_sniff_is_sip("SIP/2.0 200 OK\r\n", 17));
    CHECK(sip_sniff_is_sip("REGISTER sip:ims.mnc011.mcc460.3gppnetwork.org SIP/2.0\r\n", 60));
    CHECK(sip_sniff_is_sip("BYE tel:+8613800000000;phone-context=x SIP/2.0\r\n", 46));
    CHECK(!sip_sniff_is_sip("[-->] INVITE sip:x SIP/2.0\r\n", 28)); /* logcat wrapper */
    CHECK(!sip_sniff_is_sip("GET / HTTP/1.1\r\n", 17));
    CHECK(!sip_sniff_is_sip("SIP/2.0 XX", 10));
    CHECK(!sip_sniff_is_sip("INVITEX sip:a SIP/2.0", 20));
    CHECK(!sip_sniff_is_sip("", 0));
    return 0;
}

static int test_ipv4_udp(void) {
    static const uint8_t src[4] = { 10, 108, 3, 7 }, dst[4] = { 10, 1, 2, 3 };
    const char *msg = "INVITE sip:+8613800000000@ims.example.com SIP/2.0\r\n"
                      "CSeq: 1 INVITE\r\n"
                      "Content-Length: 0\r\n\r\n";
    int plen = (int)strlen(msg);
    uint8_t pkt[512];
    int n = make_ipv4_udp(pkt, src, dst, 5060, 5060, msg, plen);
    struct sip_sniff_pkt p;
    CHECK(sip_sniff_ipv4(pkt, n, &p));
    CHECK(p.proto == 17);
    CHECK(p.sport == 5060 && p.dport == 5060);
    CHECK(p.payload_len == plen);
    CHECK(!memcmp(p.payload, msg, (size_t)plen));
    CHECK(!p.src.v6 && p.src.b[0] == 10 && p.src.b[3] == 7);
    CHECK(sip_sniff_port_hit(&p));
    CHECK(sip_sniff_is_sip((const char *)p.payload, p.payload_len));
    /* non-5060 port is not interesting */
    n = make_ipv4_udp(pkt, src, dst, 40000, 443, msg, plen);
    CHECK(sip_sniff_ipv4(pkt, n, &p));
    CHECK(!sip_sniff_port_hit(&p));
    /* truncated capture is rejected */
    n = make_ipv4_udp(pkt, src, dst, 5060, 5060, msg, plen);
    CHECK(!sip_sniff_ipv4(pkt, n - 4, &p));
    /* non-first fragment is rejected */
    n = make_ipv4_udp(pkt, src, dst, 5060, 5060, msg, plen);
    pkt[7] = 0x10; /* fragment offset 16 */
    CHECK(!sip_sniff_ipv4(pkt, n, &p));
    return 0;
}

static int test_ipv4_tcp(void) {
    static const uint8_t src[4] = { 10, 108, 3, 7 }, dst[4] = { 10, 1, 2, 3 };
    const char *msg = "SIP/2.0 200 OK\r\nContent-Length: 0\r\n\r\n";
    int plen = (int)strlen(msg);
    uint8_t pkt[512];
    int n = make_ipv4_tcp(pkt, src, dst, 5060, 5060, msg, plen);
    struct sip_sniff_pkt p;
    CHECK(sip_sniff_ipv4(pkt, n, &p));
    CHECK(p.proto == 6);
    CHECK(p.sport == 5060 && p.dport == 5060);
    CHECK(p.payload_len == plen);
    CHECK(!memcmp(p.payload, msg, (size_t)plen));
    /* a data offset below 5 words is invalid */
    pkt[32] = 0x10;
    CHECK(!sip_sniff_ipv4(pkt, n, &p));
    return 0;
}

static int test_ipv6_udp(void) {
    uint8_t src[16] = { 0x24, 0x08, 1, 2, 3, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 7 };
    uint8_t dst[16] = { 0x24, 0x08, 9, 9, 9, 9, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1 };
    const char *msg = "SIP/2.0 200 OK\r\nContent-Length: 0\r\n\r\n";
    int plen = (int)strlen(msg);
    uint8_t pkt[512];
    int n = make_ipv6_udp(pkt, src, dst, 5060, 5060, msg, plen);
    struct sip_sniff_pkt p;
    CHECK(sip_sniff_ipv6(pkt, n, &p));
    CHECK(p.proto == 17);
    CHECK(p.sport == 5060 && p.dport == 5060);
    CHECK(p.payload_len == plen);
    CHECK(p.src.v6 && p.src.b[15] == 7);
    CHECK(sip_sniff_is_sip((const char *)p.payload, p.payload_len));
    /* fragment header is rejected */
    pkt[6] = 44;
    CHECK(!sip_sniff_ipv6(pkt, n, &p));
    return 0;
}

static int test_tcp_reassembly(void) {
    static const uint8_t src[4] = { 10, 108, 3, 7 }, dst[4] = { 10, 1, 2, 3 };
    const char *full = "INVITE sip:+8613800000000@ims.example.com SIP/2.0\r\n"
                       "CSeq: 1 INVITE\r\n"
                       "Content-Type: application/sdp\r\n"
                       "Content-Length: 32\r\n\r\n"
                       "v=0\r\nm=audio 49152 RTP/AVP 104\r\n";
    int total = (int)strlen(full);
    static struct sip_tcp_flow flows[SIP_TCP_FLOWS];
    struct sip_sniff_pkt p;
    struct seen s;
    memset(flows, 0, sizeof(flows));

    /* Two segments: headers arrive first, body second. */
    memset(&p, 0, sizeof(p));
    p.proto = 6; p.sport = 5060; p.dport = 5060;
    p.src.v6 = p.dst.v6 = 0;
    memcpy(p.src.b, src, 4); memcpy(p.dst.b, dst, 4);
    p.ul = 1;
    int head = (int)strlen(full) - 32;
    memset(&s, 0, sizeof(s));
    p.payload = (const uint8_t *)full; p.payload_len = head;
    sip_tcp_feed(flows, SIP_TCP_FLOWS, &p, capture, &s, 1);
    CHECK(s.count == 0);                                   /* waiting for body */
    p.payload = (const uint8_t *)full + head; p.payload_len = 32;
    sip_tcp_feed(flows, SIP_TCP_FLOWS, &p, capture, &s, 2);
    CHECK(s.count == 1);
    CHECK(s.len[0] == total);
    CHECK(s.ul[0] == 1);
    CHECK(!memcmp(s.text[0], full, (size_t)total));

    /* Two messages inside one segment. */
    const char *two = "SIP/2.0 100 Trying\r\nContent-Length: 0\r\n\r\n"
                      "SIP/2.0 180 Ringing\r\nContent-Length: 0\r\n\r\n";
    memset(&s, 0, sizeof(s));
    p.payload = (const uint8_t *)two; p.payload_len = (int)strlen(two);
    p.ul = 0;
    sip_tcp_feed(flows, SIP_TCP_FLOWS, &p, capture, &s, 3);
    CHECK(s.count == 2);
    CHECK(s.ul[0] == 0);
    CHECK(!memcmp(s.text[0], "SIP/2.0 100 Trying", 18));
    CHECK(!memcmp(s.text[1], "SIP/2.0 180 Ringing", 19));

    /* Garbage on the stream resynchronises by dropping the buffer. */
    memset(&s, 0, sizeof(s));
    p.payload = (const uint8_t *)"XYZ garbage without a SIP head\r\n\r\n";
    p.payload_len = (int)strlen((const char *)p.payload);
    sip_tcp_feed(flows, SIP_TCP_FLOWS, &p, capture, &s, 4);
    CHECK(s.count == 0);
    p.payload = (const uint8_t *)"SIP/2.0 200 OK\r\nContent-Length: 0\r\n\r\n";
    p.payload_len = (int)strlen((const char *)p.payload);
    sip_tcp_feed(flows, SIP_TCP_FLOWS, &p, capture, &s, 5);
    CHECK(s.count == 1);

    /* Content-Length with compact form. */
    const char *compact = "BYE sip:a@b SIP/2.0\r\nl: 8\r\n\r\n12345678";
    memset(&s, 0, sizeof(s));
    p.payload = (const uint8_t *)compact; p.payload_len = (int)strlen(compact);
    sip_tcp_feed(flows, SIP_TCP_FLOWS, &p, capture, &s, 6);
    CHECK(s.count == 1);
    CHECK(s.len[0] == (int)strlen(compact));
    return 0;
}

static int test_tcp_flow_slots(void) {
    static struct sip_tcp_flow flows[SIP_TCP_FLOWS];
    struct sip_sniff_pkt p;
    struct seen s;
    memset(flows, 0, sizeof(flows));
    memset(&s, 0, sizeof(s));
    memset(&p, 0, sizeof(p));
    p.proto = 6; p.sport = 5060; p.dport = 5060; p.ul = 1;
    /* Fill every slot with a distinct source address; the oldest must be evicted. */
    for (int i = 0; i < SIP_TCP_FLOWS + 1; i++) {
        p.src.b[0] = 10; p.src.b[1] = (uint8_t)(100 + i); p.src.b[2] = 0; p.src.b[3] = 1;
        p.dst.b[0] = 10; p.dst.b[1] = 1; p.dst.b[2] = 0; p.dst.b[3] = 1;
        p.payload = (const uint8_t *)"SIP/2.0 200 OK\r\nContent-Length: 0\r\n\r\n";
        p.payload_len = (int)strlen((const char *)p.payload);
        sip_tcp_feed(flows, SIP_TCP_FLOWS, &p, capture, &s, (int64_t)i);
    }
    CHECK(s.count == SIP_TCP_FLOWS + 1);
    return 0;
}

static int run_all(void) {
    int rc;
    if ((rc = test_is_sip())) return rc;
    if ((rc = test_ipv4_udp())) return rc;
    if ((rc = test_ipv4_tcp())) return rc;
    if ((rc = test_ipv6_udp())) return rc;
    if ((rc = test_tcp_reassembly())) return rc;
    if ((rc = test_tcp_flow_slots())) return rc;
    return 0;
}

#ifdef B193_HOST_WINDOWS
__declspec(dllexport) int test_sip_sniff(void) { return run_all(); }
#else
int main(void) {
    int rc = run_all();
    if (rc) {
        fprintf(stderr, "FAIL sip_sniff_test at line %d\n", rc);
        return 1;
    }
    puts("sip_sniff_test ok");
    return 0;
}
#endif
