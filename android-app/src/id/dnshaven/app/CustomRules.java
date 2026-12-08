package id.dnshaven.app;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** User rules (filesDir/custom-rules.txt), one per line:
 *    domain.com          block domain + subdomains
 *    *.domain.com        block subdomains only (any depth)
 *    !domain.com         allow (wins over every list)
 *    !*.domain.com       allow subdomains
 *  Allow always beats block; custom block beats built-in lists. */
public final class CustomRules {
    public enum Verdict { ALLOW, BLOCK, NONE }
    private final Set<String> blockExact = new HashSet<>();
    private final Set<String> allowExact = new HashSet<>();
    private final List<String> blockWild = new ArrayList<>();
    private final List<String> allowWild = new ArrayList<>();

    public static CustomRules load(File f) {
        CustomRules r = new CustomRules();
        if (f == null || !f.exists()) return r;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) r.addLine(line);
        } catch (Exception ignored) { }
        return r;
    }

    public void addLine(String raw) {
        String line = raw.trim().toLowerCase();
        if (line.isEmpty() || line.startsWith("#")) return;
        boolean allow = line.startsWith("!");
        if (allow) line = line.substring(1).trim();
        if (line.startsWith("*.")) {
            String suffix = line.substring(2);
            if (suffix.indexOf('.') > 0) (allow ? allowWild : blockWild).add(suffix);
        } else if (line.indexOf('.') > 0) {
            (allow ? allowExact : blockExact).add(line);
        }
    }

    public int size() { return blockExact.size() + allowExact.size() + blockWild.size() + allowWild.size(); }

    public Verdict verdict(String domain) {
        if (matches(domain, allowExact, allowWild)) return Verdict.ALLOW;
        if (matches(domain, blockExact, blockWild)) return Verdict.BLOCK;
        return Verdict.NONE;
    }

    private boolean matches(String domain, Set<String> exact, List<String> wild) {
        String n = domain;
        while (true) {
            if (exact.contains(n)) return true;
            int dot = n.indexOf('.');
            if (dot < 0) break;
            n = n.substring(dot + 1);
            if (n.isEmpty()) break;
        }
        for (String suffix : wild) {
            if (domain.length() > suffix.length() + 1 && domain.endsWith("." + suffix)) return true;
        }
        return false;
    }
}
