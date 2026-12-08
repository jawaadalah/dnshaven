package id.dnshaven.app;

import java.util.concurrent.atomic.AtomicLong;

/** Shared runtime state between MainActivity and DnsVpnService.
 *  Counters live in memory only — DNSHaven keeps no query log. */
public final class Engine {
    public static volatile BlocklistStore store = new BlocklistStore();
    public static volatile boolean running = false;
    public static volatile String lastEvent = "Siap.";
    public static final AtomicLong queries = new AtomicLong();
    public static final AtomicLong blocked = new AtomicLong();
    private Engine() {}
}
