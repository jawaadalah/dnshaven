package id.dnshaven.app;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Loads list files into sorted 64-bit domain-hash arrays.
 *  Compact by design: the 1.14M-domain panic profile needs ~9 MB as
 *  hashes instead of ~100 MB as Strings. Collision odds at 64-bit
 *  FNV-1a for ~1M entries are ~3e-8 — negligible. */
public final class BlocklistStore {
    public final Map<String, long[]> lists = new HashMap<>();
    public final Map<String, Integer> counts = new HashMap<>();

    public synchronized int loadFile(String listName, File file) {
        List<Long> hashes = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) continue;
                if (line.startsWith("0.0.0.0 ")) line = line.substring(8).trim();
                if (line.startsWith("||") && line.endsWith("^")) line = line.substring(2, line.length() - 1);
                if (line.indexOf('.') > 0) hashes.add(DnsCore.hashDomain(line.toLowerCase()));
            }
        } catch (Exception ignored) { }
        long[] arr = new long[hashes.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = hashes.get(i);
        Arrays.sort(arr);
        // dedupe
        int w = 0;
        for (int i = 0; i < arr.length; i++) {
            if (i == 0 || arr[i] != arr[i - 1]) arr[w++] = arr[i];
        }
        arr = Arrays.copyOf(arr, w);
        lists.put(listName, arr);
        counts.put(listName, arr.length);
        return arr.length;
    }

    /** Returns the name of the list blocking this domain, or null. */
    public synchronized String blockingList(String domain) {
        String n = domain;
        while (true) {
            long h = DnsCore.hashDomain(n);
            for (Map.Entry<String, long[]> e : lists.entrySet()) {
                if (Arrays.binarySearch(e.getValue(), h) >= 0) return e.getKey();
            }
            int dot = n.indexOf('.');
            if (dot < 0) return null;
            n = n.substring(dot + 1);
            if (n.isEmpty()) return null;
        }
    }

    public synchronized int totalDomains() {
        int t = 0;
        for (int c : counts.values()) t += c;
        return t;
    }
}
