package id.dnshaven.app;

import java.io.ByteArrayOutputStream;
import java.util.Set;

/** Pure-Java DNS packet core (no Android imports, desktop-testable). */
public final class DnsCore {
    private DnsCore() {}

    /** Extract the query name from a DNS message. Returns null if malformed. */
    public static String queryName(byte[] dns, int len) {
        if (len < 12) return null;
        StringBuilder sb = new StringBuilder();
        int i = 12;
        while (i < len) {
            int n = dns[i] & 0xFF;
            if (n == 0) break;
            if (n > 63 || i + 1 + n > len) return null;
            if (sb.length() > 0) sb.append('.');
            for (int j = 0; j < n; j++) sb.append((char) (dns[i + 1 + j] & 0xFF));
            i += 1 + n;
        }
        return sb.length() == 0 ? null : sb.toString().toLowerCase();
    }

    /** End offset (exclusive) of the first question section, or -1. */
    public static int questionEnd(byte[] dns, int len) {
        if (len < 12) return -1;
        int i = 12;
        while (i < len) {
            int n = dns[i] & 0xFF;
            if (n == 0) { i += 1; break; }
            if (n > 63) return -1;
            i += 1 + n;
        }
        return (i + 4 <= len) ? i + 4 : -1;
    }

    /** Blocked if the name or any parent domain is in the set. */
    public static boolean isBlocked(String name, Set<String> set) {
        String n = name;
        while (true) {
            if (set.contains(n)) return true;
            int dot = n.indexOf('.');
            if (dot < 0) return false;
            n = n.substring(dot + 1);
            if (n.indexOf('.') < 0) return set.contains(n);
        }
    }

    /** Build an NXDOMAIN response payload for a query payload. */
    public static byte[] buildNxdomain(byte[] query, int qlen) {
        int qe = questionEnd(query, qlen);
        if (qe < 0) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(query[0]); out.write(query[1]);          // id
        out.write(0x81); out.write(0x83);                  // QR RD RA, rcode=3
        out.write(0); out.write(1);                        // qdcount
        out.write(0); out.write(0);                        // ancount
        out.write(0); out.write(0);                        // nscount
        out.write(0); out.write(0);                        // arcount
        out.write(query, 12, qe - 12);                     // question
        return out.toByteArray();
    }

    /** 64-bit FNV-1a hash of a domain name — the compact blocklist key. */
    public static long hashDomain(String name) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < name.length(); i++) {
            h ^= name.charAt(i);
            h *= 0x100000001b3L;
        }
        return h;
    }

    /** Minimum TTL (seconds) across answer RRs of a DNS response, or -1. */
    public static int minTtl(byte[] dns, int len) {
        if (len < 12) return -1;
        int qd = u16(dns, 4), an = u16(dns, 6);
        int i = 12;
        for (int q = 0; q < qd; q++) {
            i = skipName(dns, i, len);
            if (i < 0 || i + 4 > len) return -1;
            i += 4;
        }
        int min = Integer.MAX_VALUE;
        for (int a = 0; a < an; a++) {
            i = skipName(dns, i, len);
            if (i < 0 || i + 10 > len) return -1;
            long ttl = ((long) (dns[i + 4] & 0xFF) << 24) | ((dns[i + 5] & 0xFF) << 16)
                    | ((dns[i + 6] & 0xFF) << 8) | (dns[i + 7] & 0xFF);
            int rdlen = u16(dns, i + 8);
            if (ttl < min) min = (int) ttl;
            i += 10 + rdlen;
            if (i > len) return -1;
        }
        return min == Integer.MAX_VALUE ? -1 : min;
    }

    private static int skipName(byte[] dns, int i, int len) {
        while (i < len) {
            int n = dns[i] & 0xFF;
            if (n == 0) return i + 1;
            if ((n & 0xC0) == 0xC0) return i + 2;
            if (n > 63) return -1;
            i += 1 + n;
        }
        return -1;
    }

    /** Build a minimal DNS query message (RD set, one question). */
    public static byte[] buildQuery(String name, int qtype, int id) {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        o.write(id >> 8); o.write(id);
        o.write(0x01); o.write(0x00);
        o.write(0); o.write(1); o.write(0); o.write(0); o.write(0); o.write(0); o.write(0); o.write(0);
        for (String part : name.split("\\.")) {
            o.write(part.length());
            for (int i = 0; i < part.length(); i++) o.write(part.charAt(i));
        }
        o.write(0); o.write(qtype >> 8); o.write(qtype); o.write(0); o.write(1);
        return o.toByteArray();
    }

    /** SHA-256 hex of a byte array (list integrity verification). */
    public static String sha256Hex(byte[] data) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    /** Concatenated character-strings of the first TXT answer, or null. */
    public static String firstTxtRecord(byte[] dns, int len) {
        if (len < 12) return null;
        int qd = u16(dns, 4), an = u16(dns, 6);
        int i = 12;
        for (int q = 0; q < qd; q++) {
            i = skipName(dns, i, len);
            if (i < 0 || i + 4 > len) return null;
            i += 4;
        }
        for (int a = 0; a < an; a++) {
            i = skipName(dns, i, len);
            if (i < 0 || i + 10 > len) return null;
            int type = u16(dns, i);
            int rdlen = u16(dns, i + 8);
            int rdata = i + 10;
            if (type == 16 && rdata + rdlen <= len) {
                StringBuilder sb = new StringBuilder();
                int j = rdata;
                while (j < rdata + rdlen) {
                    int n = dns[j] & 0xFF;
                    j++;
                    for (int k = 0; k < n && j < rdata + rdlen; k++) sb.append((char) (dns[j++] & 0xFF));
                }
                return sb.toString();
            }
            i = rdata + rdlen;
        }
        return null;
    }

    /** Offset of the UDP payload in an IPv4 packet, or -1 if not UDP. */
    public static int udpPayloadOffset(byte[] pkt, int len) {
        if (len < 20) return -1;
        int ihl = (pkt[0] & 0x0F) * 4;
        if ((pkt[0] >> 4) != 4 || ihl < 20 || len < ihl + 8) return -1;
        if ((pkt[9] & 0xFF) != 17) return -1;              // not UDP
        return ihl + 8;
    }

    public static int u16(byte[] b, int off) { return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF); }

    /** Build a full IPv4/UDP response packet for a request packet + DNS payload. */
    public static byte[] buildUdpResponse(byte[] req, int reqLen, byte[] dnsPayload) {
        int ihl = (req[0] & 0x0F) * 4;
        int total = ihl + 8 + dnsPayload.length;
        byte[] out = new byte[total];
        // IP header: copy request header, swap addresses
        System.arraycopy(req, 0, out, 0, ihl);
        out[2] = (byte) (total >> 8); out[3] = (byte) total;
        out[8] = 64;                                       // TTL
        System.arraycopy(req, 12, out, 16, 4);             // dst = req src
        System.arraycopy(req, 16, out, 12, 4);             // src = req dst
        out[10] = 0; out[11] = 0;
        int ipSum = checksum(out, 0, ihl);
        out[10] = (byte) (ipSum >> 8); out[11] = (byte) ipSum;
        // UDP header: swap ports
        int u = ihl;
        out[u] = req[u + 2]; out[u + 1] = req[u + 3];
        out[u + 2] = req[u]; out[u + 3] = req[u + 1];
        int ulen = 8 + dnsPayload.length;
        out[u + 4] = (byte) (ulen >> 8); out[u + 5] = (byte) ulen;
        out[u + 6] = 0; out[u + 7] = 0;
        System.arraycopy(dnsPayload, 0, out, u + 8, dnsPayload.length);
        int udpSum = udpChecksum(out, ihl, ulen);
        out[u + 6] = (byte) (udpSum >> 8); out[u + 7] = (byte) udpSum;
        return out;
    }

    /** True when the IPv4 header checksum in the packet verifies. */
    public static boolean verifyIpChecksum(byte[] pkt) {
        int ihl = (pkt[0] & 0x0F) * 4;
        return checksum(pkt, 0, ihl) == 0;
    }

    static int checksum(byte[] b, int off, int len) {
        long sum = 0;
        for (int i = 0; i < len - 1; i += 2) sum += ((b[off + i] & 0xFF) << 8) | (b[off + i + 1] & 0xFF);
        if (len % 2 == 1) sum += (b[off + len - 1] & 0xFF) << 8;
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        return (int) (~sum & 0xFFFF);
    }

    static int udpChecksum(byte[] pkt, int ihl, int ulen) {
        long sum = 0;
        // pseudo-header: src, dst, zero+protocol, udp length
        for (int i = 12; i < 20; i += 2) sum += ((pkt[i] & 0xFF) << 8) | (pkt[i + 1] & 0xFF);
        sum += 17; sum += ulen;
        byte[] seg = new byte[ulen];
        System.arraycopy(pkt, ihl, seg, 0, ulen);
        seg[6] = 0; seg[7] = 0;
        for (int i = 0; i < ulen - 1; i += 2) sum += ((seg[i] & 0xFF) << 8) | (seg[i + 1] & 0xFF);
        if (ulen % 2 == 1) sum += (seg[ulen - 1] & 0xFF) << 8;
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        int res = (int) (~sum & 0xFFFF);
        return res == 0 ? 0xFFFF : res;
    }
}
