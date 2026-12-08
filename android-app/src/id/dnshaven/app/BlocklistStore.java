package id.dnshaven.app;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Loads downloaded/bundled list files and answers block lookups per list. */
public final class BlocklistStore {
    public final Map<String, Set<String>> lists = new HashMap<>();
    public final Map<String, Integer> counts = new HashMap<>();

    public synchronized int loadFile(String listName, File file) {
        Set<String> set = new HashSet<>();
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) continue;
                if (line.startsWith("0.0.0.0 ")) line = line.substring(8).trim();
                if (line.startsWith("||") && line.endsWith("^")) line = line.substring(2, line.length() - 1);
                if (line.indexOf('.') > 0) set.add(line.toLowerCase());
            }
        } catch (Exception ignored) { }
        lists.put(listName, set);
        counts.put(listName, set.size());
        return set.size();
    }

    /** Returns the name of the list blocking this domain, or null. */
    public synchronized String blockingList(String domain) {
        for (Map.Entry<String, Set<String>> e : lists.entrySet()) {
            if (DnsCore.isBlocked(domain, e.getValue())) return e.getKey();
        }
        return null;
    }

    public synchronized int totalDomains() {
        int t = 0;
        for (int c : counts.values()) t += c;
        return t;
    }
}
