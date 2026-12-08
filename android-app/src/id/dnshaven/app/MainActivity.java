package id.dnshaven.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private static final int NAVY = Color.rgb(10, 25, 49);
    private static final int BLUE = Color.rgb(37, 99, 235);
    private static final int CYAN = Color.rgb(14, 116, 233);
    private TextView status, counters, updateInfo, checkResult;
    private ProgressBar progress;
    private SharedPreferences prefs;
    private final Map<String, CheckBox> listChecks = new LinkedHashMap<>();
    private final Handler handler = new Handler();
    private EditText nextdnsHost;
    private final Map<Integer, String> dohByRadio = new LinkedHashMap<>();

    private static final Map<String, String> LIST_LABELS = new LinkedHashMap<>();
    static {
        LIST_LABELS.put("standard", "Standar (±200 rb domain)");
        LIST_LABELS.put("full", "Full Protection (±455 rb)");
        LIST_LABELS.put("leakshield", "LeakShield ID — judol/pinjol/ancaman lokal (±44 rb)");
        LIST_LABELS.put("replay", "ReplayShield — perekam perilaku (53)");
        LIST_LABELS.put("anak", "Profil Anak (±384 rb)");
        LIST_LABELS.put("panic", "Profil Panic (±1,14 jt)");
        LIST_LABELS.put("gamer", "Profil Gamer (±88 rb)");
        LIST_LABELS.put("hemat", "Profil Hemat (±90 rb)");
        LIST_LABELS.put("kerja", "Profil Kerja (±224 rb)");
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("dnshaven", MODE_PRIVATE);
        ListUpdater.ensureBundled(this);
        buildUi();
        handler.post(ticker);
    }

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            status.setText(Engine.running ? "● AKTIF" : "○ MATI");
            status.setTextColor(Engine.running ? Color.rgb(22, 163, 74) : Color.GRAY);
            counters.setText("Query sesi ini: " + Engine.queries.get()
                    + " • Diblokir: " + Engine.blocked.get()
                    + " • Domain dimuat: " + Engine.store.totalDomains()
                    + "\n" + Engine.lastEvent);
            handler.postDelayed(this, 1000);
        }
    };

    private TextView label(String text, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 36, 40, 36);

        TextView title = label("🛡 DNSHaven", 26, NAVY, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = label("Blocklist DNS milikmu sendiri — dari github.com/jawaadalah/dnshaven.\nTanpa log: statistik hanya hidup di memori sesi ini.", 13, Color.DKGRAY, false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);

        status = label("○ MATI", 18, Color.GRAY, true);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 24, 0, 4);
        root.addView(status);
        counters = label("", 13, Color.DKGRAY, false);
        counters.setGravity(Gravity.CENTER);
        root.addView(counters);

        Button toggle = new Button(this);
        toggle.setText("NYALAKAN / MATIKAN PERLINDUNGAN");
        toggle.setBackgroundColor(BLUE);
        toggle.setTextColor(Color.WHITE);
        toggle.setOnClickListener(v -> toggleVpn());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 20, 0, 8);
        root.addView(toggle, lp);

        root.addView(label("Pilih list (centang lalu unduh yang belum ada):", 15, NAVY, true));
        for (Map.Entry<String, String> e : LIST_LABELS.entrySet()) {
            CheckBox cb = new CheckBox(this);
            File f = ListUpdater.listFile(this, e.getKey());
            cb.setText(e.getValue() + (f.exists() ? "" : "  — belum diunduh"));
            cb.setChecked(prefs.getBoolean("list_" + e.getKey(), "standard".equals(e.getKey())));
            cb.setOnCheckedChangeListener((b, checked) ->
                    prefs.edit().putBoolean("list_" + e.getKey(), checked).apply());
            listChecks.put(e.getKey(), cb);
            root.addView(cb);
        }

        Button update = new Button(this);
        update.setText("UNDUH / PERBARUI LIST TERPILIH");
        update.setBackgroundColor(CYAN);
        update.setTextColor(Color.WHITE);
        update.setOnClickListener(v -> downloadSelected());
        root.addView(update, lp);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.GONE);
        root.addView(progress);
        updateInfo = label("", 12, Color.DKGRAY, false);
        root.addView(updateInfo);

        root.addView(label("Upstream (penerus query yang lolos):", 15, NAVY, true));
        RadioGroup rg = new RadioGroup(this);
        addDoh(rg, "Cloudflare DoH (bawaan)", "https://dns.cloudflare.com/dns-query");
        addDoh(rg, "Quad9 DoH", "https://dns.quad9.net/dns-query");
        addDoh(rg, "AdGuard DoH", "https://dns.adguard-dns.com/dns-query");
        addDoh(rg, "NextDNS DoH (isi ID profilmu di bawah)", "https://dns.nextdns.io/");
        root.addView(rg);
        nextdnsHost = new EditText(this);
        nextdnsHost.setHint("ID profil NextDNS (mis. abc123) — hanya untuk opsi NextDNS");
        nextdnsHost.setText(prefs.getString("nextdns_id", ""));
        root.addView(nextdnsHost);
        rg.setOnCheckedChangeListener((g, id) -> applyDoh(id));

        root.addView(label("Cek domain (diblokir list mana?):", 15, NAVY, true));
        EditText domain = new EditText(this);
        domain.setHint("mis. doubleclick.net");
        root.addView(domain);
        Button check = new Button(this);
        check.setText("CEK DOMAIN");
        check.setOnClickListener(v -> {
            String d = domain.getText().toString().trim().toLowerCase();
            if (d.isEmpty()) return;
            ensureActivityStore();
            String hit = Engine.store.blockingList(d);
            checkResult.setText(hit != null
                    ? "⛔ " + d + " DIBLOKIR oleh list: " + hit
                    : "✅ " + d + " tidak diblokir list yang aktif/terunduh.");
        });
        root.addView(check);
        checkResult = label("", 13, Color.DKGRAY, false);
        root.addView(checkResult);

        TextView foot = label("v1.0.0 • List diperbarui otomatis dari repo dnshaven (jadwal harian GitHub Actions).\nMatikan dari tombol di atas atau dari notifikasi VPN sistem.", 11, Color.GRAY, false);
        foot.setPadding(0, 28, 0, 0);
        root.addView(foot);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    private void addDoh(RadioGroup rg, String text, String url) {
        RadioButton rb = new RadioButton(this);
        rb.setText(text);
        rb.setId(View.generateViewId());
        dohByRadio.put(rb.getId(), url);
        rb.setChecked(url.equals(prefs.getString("doh_url", "https://dns.cloudflare.com/dns-query"))
                || (url.endsWith("nextdns.io/") && prefs.getString("doh_url", "").contains("nextdns")));
        rg.addView(rb);
    }

    private void applyDoh(int radioId) {
        String base = dohByRadio.get(radioId);
        if (base == null) return;
        String url = base;
        if (base.contains("nextdns")) {
            String id = nextdnsHost.getText().toString().trim();
            prefs.edit().putString("nextdns_id", id).apply();
            if (!id.isEmpty()) url = "https://dns.nextdns.io/" + id;
        }
        prefs.edit().putString("doh_url", url).apply();
        Engine.lastEvent = "Upstream diatur: " + url + (Engine.running ? " (berlaku setelah VPN dinyalakan ulang)" : "");
    }

    private void ensureActivityStore() {
        if (Engine.store.totalDomains() > 0) return;
        BlocklistStore s = new BlocklistStore();
        for (String key : ListUpdater.FILES.keySet()) {
            File f = ListUpdater.listFile(this, key);
            if (f.exists()) s.loadFile(key, f);
        }
        Engine.store = s;
    }

    private void downloadSelected() {
        progress.setVisibility(View.VISIBLE);
        progress.setIndeterminate(true);
        final int[] remaining = {0};
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, CheckBox> e : listChecks.entrySet()) {
            if (!e.getValue().isChecked()) continue;
            if ("standard".equals(e.getKey()) && ListUpdater.listFile(this, "standard").exists()) continue;
            remaining[0]++;
        }
        if (remaining[0] == 0) {
            // still refresh the standard list from the repo (it updates daily)
            remaining[0] = 1;
            startOne("standard", remaining, sb);
            return;
        }
        for (Map.Entry<String, CheckBox> e : listChecks.entrySet()) {
            if (!e.getValue().isChecked() || "standard".equals(e.getKey())) continue;
            startOne(e.getKey(), remaining, sb);
        }
    }

    private void startOne(String key, int[] remaining, StringBuilder sb) {
        ListUpdater.download(this, key, new ListUpdater.Progress() {
            @Override public void onProgress(String k, long bytes) { }
            @Override public void onDone(String k, boolean ok, String msg) {
                runOnUiThread(() -> {
                    sb.append(ok ? "✓ " : "✗ ").append(k).append(": ").append(msg).append("\n");
                    if (--remaining[0] <= 0) {
                        progress.setVisibility(View.GONE);
                        updateInfo.setText(sb.toString());
                        Engine.lastEvent = "List diperbarui. Nyalakan ulang VPN agar list baru dipakai.";
                        rebuildChecks();
                    }
                });
            }
        });
    }

    private void rebuildChecks() {
        for (Map.Entry<String, CheckBox> e : listChecks.entrySet()) {
            File f = ListUpdater.listFile(this, e.getKey());
            String base = LIST_LABELS.get(e.getKey());
            e.getValue().setText(base + (f.exists() ? "" : "  — belum diunduh"));
        }
    }

    private void toggleVpn() {
        if (Engine.running) {
            startService(new Intent(this, DnsVpnService.class).setAction(DnsVpnService.ACTION_STOP));
            Engine.lastEvent = "Dimatikan.";
            return;
        }
        Intent prep = VpnService.prepare(this);
        if (prep != null) {
            startActivityForResult(prep, 42);
        } else {
            startService(new Intent(this, DnsVpnService.class));
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == 42 && res == RESULT_OK) {
            startService(new Intent(this, DnsVpnService.class));
        } else if (req == 42) {
            Engine.lastEvent = "Izin VPN ditolak — perlindungan tidak jalan.";
        }
        super.onActivityResult(req, res, data);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(ticker);
        super.onDestroy();
    }
}
