import id.dnshaven.app.*;
import java.io.File;
import java.util.*;

public class TestCore {
    static byte[] query(String name, int id) {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        o.write(id >> 8); o.write(id);
        o.write(0x01); o.write(0x00);
        o.write(0); o.write(1); o.write(0); o.write(0); o.write(0); o.write(0); o.write(0); o.write(0);
        for (String part : name.split("\\.")) { o.write(part.length()); for (char c : part.toCharArray()) o.write(c); }
        o.write(0); o.write(0); o.write(1); o.write(0); o.write(1);
        return o.toByteArray();
    }
    public static void main(String[] a) throws Exception {
        int pass = 0;
        byte[] q = query("Ads.DoubleClick.net", 0x1234);
        String name = DnsCore.queryName(q, q.length);
        if ("ads.doubleclick.net".equals(name)) pass++;
        Set<String> set = new HashSet<>(Arrays.asList("doubleclick.net", "tracker.example.com"));
        if (DnsCore.isBlocked("ads.doubleclick.net", set)) pass++;
        if (DnsCore.isBlocked("doubleclick.net", set)) pass++;
        if (!DnsCore.isBlocked("google.com", set)) pass++;
        if (!DnsCore.isBlocked("notdoubleclick.net", set)) pass++;
        byte[] nx = DnsCore.buildNxdomain(q, q.length);
        if (nx != null && (nx[3] & 0x0F) == 3 && nx[0] == 0x12 && nx[1] == 0x34) pass++;
        // fake IPv4/UDP packet carrying the query: 20B IP + 8B UDP + query
        byte[] pkt = new byte[20 + 8 + q.length];
        pkt[0] = 0x45; pkt[9] = 17;
        pkt[12] = 10; pkt[15] = 2; pkt[16] = 1; pkt[19] = 1;   // src 10.0.0.2 dst 1.1.1.1
        pkt[20] = (byte) 0xC0; pkt[21] = 0x00; pkt[22] = 0; pkt[23] = 53; // sport 49152 dport 53
        System.arraycopy(q, 0, pkt, 28, q.length);
        int off = DnsCore.udpPayloadOffset(pkt, pkt.length);
        if (off == 28) pass++;
        byte[] resp = DnsCore.buildUdpResponse(pkt, pkt.length, nx);
        if (resp[12] == 1 && resp[15] == 1 && resp[16] == 10 && (resp[22] & 0xFF) == 0xC0) pass++;
        if (DnsCore.verifyIpChecksum(resp)) pass++;  // valid IP checksum verifies to 0
        // real bundled standard list
        BlocklistStore store = new BlocklistStore();
        int n = store.loadFile("standard", new File("../assets/blocklist-standard.txt"));
        System.out.println("standard list loaded: " + n);
        if (n > 150000) pass++;
        if ("standard".equals(store.blockingList("doubleclick.net"))) pass++;
        if (store.blockingList("google.com") == null) pass++;
        if (store.blockingList("facebook.com") == null) pass++;
        // minTtl: fake response, one answer RR with TTL 300
        java.io.ByteArrayOutputStream r = new java.io.ByteArrayOutputStream();
        r.write(0x12); r.write(0x34); r.write(0x81); r.write(0x80);
        r.write(0); r.write(1); r.write(0); r.write(1); r.write(0); r.write(0); r.write(0); r.write(0);
        r.write(6); for (char c : "google".toCharArray()) r.write(c);
        r.write(3); for (char c : "com".toCharArray()) r.write(c);
        r.write(0); r.write(0); r.write(1); r.write(0); r.write(1);
        r.write(0xC0); r.write(0x0C); r.write(0); r.write(1); r.write(0); r.write(1);
        r.write(0); r.write(0); r.write(1); r.write(44);   // TTL 300
        r.write(0); r.write(4); r.write(1); r.write(2); r.write(3); r.write(4);
        byte[] respDns = r.toByteArray();
        if (DnsCore.minTtl(respDns, respDns.length) == 300) pass++;
        if (DnsCore.minTtl(q, q.length) == -1) pass++;
        // hash collision sanity + panic profile compact load (timed)
        long t0 = System.currentTimeMillis();
        BlocklistStore big = new BlocklistStore();
        int pn = big.loadFile("panic", new File("../../lists/profiles/panic.txt"));
        long ms = System.currentTimeMillis() - t0;
        System.out.println("panic loaded: " + pn + " domains in " + ms + " ms (hash-array model)");
        if (pn > 1000000) pass++;
        if (big.blockingList("doubleclick.net") != null) pass++;
        if (big.blockingList("google.com") == null) pass++;
        if (big.blockingList("facebook.com") == null) pass++;
        System.out.println("TEST PASS " + pass + "/19");
        if (pass != 19) System.exit(1);
    }
}
