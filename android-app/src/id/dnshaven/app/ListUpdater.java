package id.dnshaven.app;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ListUpdater {
    public static final String BASE = "https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/";
    public static final Map<String, String> FILES = new LinkedHashMap<>();
    static {
        FILES.put("standard", "blocklist.txt");
        FILES.put("full", "blocklist-full.txt");
        FILES.put("leakshield", "blocklist-leakshield-id.txt");
        FILES.put("cloak", "blocklist-cloakshield.txt");
        FILES.put("pixel", "blocklist-pixelshield.txt");
        FILES.put("replay", "blocklist-replay.txt");
        FILES.put("anak", "profiles/anak.txt");
        FILES.put("panic", "profiles/panic.txt");
        FILES.put("gamer", "profiles/gamer.txt");
        FILES.put("hemat", "profiles/hemat.txt");
        FILES.put("kerja", "profiles/kerja.txt");
    }
    private ListUpdater() {}

    public static File listsDir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "lists");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File listFile(Context ctx, String key) {
        return new File(listsDir(ctx), key + ".txt");
    }

    /** Copy the bundled standard list on first launch so the app works offline. */
    public static void ensureBundled(Context ctx) {
        File f = listFile(ctx, "standard");
        if (f.exists() && f.length() > 100000) return;
        try (InputStream in = ctx.getAssets().open("blocklist-standard.txt");
             FileOutputStream out = new FileOutputStream(f)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (Exception ignored) { }
    }

    public interface Progress { void onProgress(String key, long bytes); void onDone(String key, boolean ok, String message); }

    /** Fetch the checksum manifest (best effort) and return the expected
     *  SHA-256 for a repo file name, or null when unavailable. */
    private static String expectedHash(Context ctx, String repoFile) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(BASE + "SHA256SUMS.txt").openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(30000);
            if (c.getResponseCode() != 200) return null;
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            }
            for (String line : bos.toString("UTF-8").split("\n")) {
                String[] parts = line.trim().split("\\s+", 2);
                if (parts.length == 2 && parts[1].equals(repoFile)) return parts[0];
            }
        } catch (Exception ignored) { }
        return null;
    }

    private static String sha256File(File f) throws Exception {
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        try (InputStream in = new java.io.FileInputStream(f)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    public static void download(Context ctx, String key, Progress cb) {
        new Thread(() -> {
            File tmp = new File(listsDir(ctx), key + ".tmp");
            try {
                String expected = expectedHash(ctx, FILES.get(key));
                HttpURLConnection c = (HttpURLConnection) new URL(BASE + FILES.get(key)).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(120000);
                c.connect();
                if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                long total = 0;
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); total += n; cb.onProgress(key, total); }
                }
                String note;
                if (expected != null) {
                    String actual = sha256File(tmp);
                    if (!actual.equals(expected)) {
                        tmp.delete();
                        cb.onDone(key, false, "hash tidak cocok — file ditolak demi keamanan");
                        return;
                    }
                    note = " ✓ terverifikasi SHA-256";
                } else {
                    note = " (manifest hash tidak tersedia — tanpa verifikasi)";
                }
                File dest = listFile(ctx, key);
                if (dest.exists()) dest.delete();
                if (!tmp.renameTo(dest)) throw new Exception("rename failed");
                cb.onDone(key, true, total / 1024 + " KB" + note);
            } catch (Exception e) {
                tmp.delete();
                cb.onDone(key, false, String.valueOf(e.getMessage()));
            }
        }, "dnshaven-download-" + key).start();
    }
}
