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
    public static final AtomicLong chaff = new AtomicLong();
    public static volatile CustomRules rules = new CustomRules();
    /** Last blocked events (domain + list + time), memory only. */
    public static final java.util.Deque<String[]> blockedLog =
            new java.util.ArrayDeque<>();
    public static final java.util.Set<String> uniqueBlocked =
            java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private static String lastKey = "";
    private static long lastAt = 0;
    /** Burst-aware logging: the same domain+list within 15 s folds into
     *  the newest row with a xN counter instead of flooding the table. */
    public static void logBlocked(String domain, String list) {
        uniqueBlocked.add(domain);
        long now = System.currentTimeMillis();
        String key = domain + "|" + list;
        synchronized (blockedLog) {
            if (key.equals(lastKey) && now - lastAt < 15000 && !blockedLog.isEmpty()) {
                String[] first = blockedLog.peekFirst();
                int n = 1;
                try { n = Integer.parseInt(first[3]); } catch (Exception ignored) { }
                first[3] = String.valueOf(n + 1);
                first[2] = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                        .format(new java.util.Date(now));
            } else {
                blockedLog.addFirst(new String[]{domain, list,
                        new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                                .format(new java.util.Date(now)), "1"});
                while (blockedLog.size() > 20) blockedLog.removeLast();
            }
            lastKey = key;
            lastAt = now;
        }
    }
    private Engine() {}
}
