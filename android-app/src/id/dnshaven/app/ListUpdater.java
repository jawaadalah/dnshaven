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

    public static void download(Context ctx, String key, Progress cb) {
        new Thread(() -> {
            File tmp = new File(listsDir(ctx), key + ".tmp");
            try {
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
                File dest = listFile(ctx, key);
                if (dest.exists()) dest.delete();
                if (!tmp.renameTo(dest)) throw new Exception("rename failed");
                cb.onDone(key, true, total / 1024 + " KB");
            } catch (Exception e) {
                tmp.delete();
                cb.onDone(key, false, String.valueOf(e.getMessage()));
            }
        }, "dnshaven-download-" + key).start();
    }
}
