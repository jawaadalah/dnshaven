package id.dnshaven.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
    // Palette — modern slate + brand navy/blue
    private static final int BG = Color.rgb(238, 242, 247);
    private static final int CARD = Color.WHITE;
    private static final int NAVY = Color.rgb(10, 25, 49);
    private static final int NAVY2 = Color.rgb(16, 42, 82);
    private static final int BLUE = Color.rgb(37, 99, 235);
    private static final int SKY = Color.rgb(56, 150, 255);
    private static final int INK = Color.rgb(17, 24, 39);
    private static final int MUTED = Color.rgb(100, 116, 139);
    private static final int LINE = Color.rgb(226, 232, 240);
    private static final int GREEN = Color.rgb(34, 197, 94);
    private static final int RED = Color.rgb(239, 68, 68);
    private static final int FIELD = Color.rgb(241, 245, 249);

    private TextView statusLine, counters, updateInfo, checkResult;
    private Button toggleBtn;
    private ProgressBar progress;
    private SharedPreferences prefs;
    private final Map<String, CheckBox> listChecks = new LinkedHashMap<>();
    private final Handler handler = new Handler();
    private EditText nextdnsHost;
    private final Map<Integer, String> dohByRadio = new LinkedHashMap<>();

    private static final Map<String, String> LIST_LABELS = new LinkedHashMap<>();
    static {
        LIST_LABELS.put("standard", "Standar · ±200 rb domain");
        LIST_LABELS.put("full", "Full Protection · ±455 rb");
        LIST_LABELS.put("leakshield", "LeakShield ID · judol, pinjol, ancaman lokal");
        LIST_LABELS.put("replay", "ReplayShield · perekam perilaku");
        LIST_LABELS.put("anak", "Profil Anak · ±384 rb");
        LIST_LABELS.put("panic", "Profil Panic · ±1,14 jt");
        LIST_LABELS.put("gamer", "Profil Gamer · ±88 rb");
        LIST_LABELS.put("hemat", "Profil Hemat · ±90 rb");
        LIST_LABELS.put("kerja", "Profil Kerja · ±224 rb");
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable roundedStroke(int color, float radiusDp, int strokeColor) {
        GradientDrawable g = rounded(color, radiusDp);
        g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(roundedStroke(CARD, 18, LINE));
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(14), 0, 0);
        c.setLayoutParams(lp);
        return c;
    }

    private Button primaryButton(String label, int bg, int fg) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fg);
        b.setBackground(rounded(bg, 14));
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
        lp.setMargins(0, dp(12), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setBackground(roundedStroke(FIELD, 12, LINE));
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(10), 0, 0);
        e.setLayoutParams(lp);
        return e;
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
            boolean on = Engine.running;
            statusLine.setText(on ? "●  Aktif — kamu terlindungi" : "○  Nonaktif");
            statusLine.setTextColor(on ? GREEN : Color.rgb(148, 163, 184));
            counters.setText("Query " + Engine.queries.get()
                    + "   ·   Diblokir " + Engine.blocked.get()
                    + "   ·   " + Engine.store.totalDomains() + " domain\n" + Engine.lastEvent);
            toggleBtn.setText(on ? "Matikan Perlindungan" : "Nyalakan Perlindungan");
            toggleBtn.setBackground(rounded(on ? RED : SKY, 14));
            handler.postDelayed(this, 1000);
        }
    };

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(24));

        // ---- Header card (navy gradient) ----
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{NAVY, NAVY2});
        grad.setCornerRadius(dp(22));
        header.setBackground(grad);
        header.setPadding(dp(20), dp(20), dp(20), dp(20));

        TextView title = text("🛡  DNSHaven", 24, Color.WHITE, true);
        header.addView(title);
        TextView sub = text("DNS pribadi tanpa log — list dari repo dnshaven milikmu.\nStatistik hanya di memori sesi ini, tidak pernah disimpan.",
                12.5f, Color.rgb(176, 197, 224), false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.setMargins(0, dp(6), 0, 0);
        header.addView(sub, subLp);

        statusLine = text("○  Nonaktif", 15, Color.rgb(148, 163, 184), true);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-1, -2);
        stLp.setMargins(0, dp(16), 0, 0);
        header.addView(statusLine, stLp);
        counters = text("", 12.5f, Color.rgb(203, 216, 235), false);
        header.addView(counters);

        toggleBtn = primaryButton("Nyalakan Perlindungan", SKY, Color.WHITE);
        toggleBtn.setOnClickListener(v -> toggleVpn());
        header.addView(toggleBtn);
        root.addView(header);

        // ---- Lists card ----
        LinearLayout lists = card();
        lists.addView(text("List Perlindungan", 16, INK, true));
        lists.addView(text("Centang list yang dipakai, lalu unduh yang belum ada.", 12.5f, MUTED, false));
        for (Map.Entry<String, String> e : LIST_LABELS.entrySet()) {
            CheckBox cb = new CheckBox(this);
            File f = ListUpdater.listFile(this, e.getKey());
            cb.setText(e.getValue() + (f.exists() ? "" : "  ·  belum diunduh"));
            cb.setTextSize(14);
            cb.setTextColor(INK);
            cb.setPadding(0, dp(6), 0, dp(6));
            cb.setChecked(prefs.getBoolean("list_" + e.getKey(), "standard".equals(e.getKey())));
            cb.setOnCheckedChangeListener((b, checked) ->
                    prefs.edit().putBoolean("list_" + e.getKey(), checked).apply());
            listChecks.put(e.getKey(), cb);
            lists.addView(cb);
        }
        Button update = primaryButton("Unduh / Perbarui List", BLUE, Color.WHITE);
        update.setOnClickListener(v -> downloadSelected());
        lists.addView(update);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.GONE);
        lists.addView(progress);
        updateInfo = text("", 12, MUTED, false);
        lists.addView(updateInfo);
        root.addView(lists);

        // ---- Upstream card ----
        LinearLayout up = card();
        up.addView(text("Upstream DoH", 16, INK, true));
        up.addView(text("Penerus terenkripsi untuk query yang lolos filter.", 12.5f, MUTED, false));
        RadioGroup rg = new RadioGroup(this);
        LinearLayout.LayoutParams rgLp = new LinearLayout.LayoutParams(-1, -2);
        rgLp.setMargins(0, dp(6), 0, 0);
        rg.setLayoutParams(rgLp);
        addDoh(rg, "Cloudflare (bawaan)", "https://dns.cloudflare.com/dns-query");
        addDoh(rg, "Quad9", "https://dns.quad9.net/dns-query");
        addDoh(rg, "AdGuard", "https://dns.adguard-dns.com/dns-query");
        addDoh(rg, "NextDNS — pakai ID profilmu", "https://dns.nextdns.io/");
        up.addView(rg);
        nextdnsHost = field("ID profil NextDNS (mis. abc123)");
        nextdnsHost.setText(prefs.getString("nextdns_id", ""));
        up.addView(nextdnsHost);
        rg.setOnCheckedChangeListener((g, id) -> applyDoh(id));
        root.addView(up);

        // ---- Domain check card ----
        LinearLayout checkCard = card();
        checkCard.addView(text("Cek Domain", 16, INK, true));
        checkCard.addView(text("Domain ini diblokir list yang mana?", 12.5f, MUTED, false));
        EditText domain = field("mis. doubleclick.net");
        checkCard.addView(domain);
        Button check = primaryButton("Cek Sekarang", NAVY, Color.WHITE);
        check.setOnClickListener(v -> {
            String d = domain.getText().toString().trim().toLowerCase();
            if (d.isEmpty()) return;
            ensureActivityStore();
            String hit = Engine.store.blockingList(d);
            checkResult.setText(hit != null
                    ? "⛔  " + d + " diblokir oleh list: " + hit
                    : "✅  " + d + " tidak diblokir list yang aktif/terunduh.");
            checkResult.setTextColor(hit != null ? RED : Color.rgb(22, 163, 74));
        });
        checkCard.addView(check);
        checkResult = text("", 13, MUTED, false);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(-1, -2);
        crLp.setMargins(0, dp(10), 0, 0);
        checkCard.addView(checkResult, crLp);
        root.addView(checkCard);

        TextView foot = text("DNSHaven v1.0.1 · github.com/jawaadalah/dnshaven\nList diperbarui harian oleh GitHub Actions di repo.",
                11, MUTED, false);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(-1, -2);
        fLp.setMargins(0, dp(18), 0, 0);
        root.addView(foot, fLp);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.addView(root);
        setContentView(sv);
    }

    private void addDoh(RadioGroup rg, String label, String url) {
        RadioButton rb = new RadioButton(this);
        rb.setText(label);
        rb.setTextSize(14);
        rb.setTextColor(INK);
        rb.setPadding(0, dp(5), 0, dp(5));
        rb.setId(View.generateViewId());
        dohByRadio.put(rb.getId(), url);
        rb.setChecked(url.equals(prefs.getString("doh_url", "https://dns.cloudflare.com/dns-query"))
                || (url.contains("nextdns") && prefs.getString("doh_url", "").contains("nextdns")));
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
        Engine.lastEvent = "Upstream: " + url + (Engine.running ? " (berlaku saat VPN dinyalakan ulang)" : "");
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
                        Engine.lastEvent = "List diperbarui — nyalakan ulang VPN agar dipakai.";
                        rebuildChecks();
                    }
                });
            }
        });
    }

    private void rebuildChecks() {
        for (Map.Entry<String, CheckBox> e : listChecks.entrySet()) {
            File f = ListUpdater.listFile(this, e.getKey());
            e.getValue().setText(LIST_LABELS.get(e.getKey()) + (f.exists() ? "" : "  ·  belum diunduh"));
        }
    }

    private void toggleVpn() {
        if (Engine.running) {
            startService(new Intent(this, DnsVpnService.class).setAction(DnsVpnService.ACTION_STOP));
            Engine.lastEvent = "Dimatikan.";
            return;
        }
        Intent prep = VpnService.prepare(this);
        if (prep != null) startActivityForResult(prep, 42);
        else startService(new Intent(this, DnsVpnService.class));
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == 42 && res == RESULT_OK) startService(new Intent(this, DnsVpnService.class));
        else if (req == 42) Engine.lastEvent = "Izin VPN ditolak — perlindungan tidak jalan.";
        super.onActivityResult(req, res, data);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(ticker);
        super.onDestroy();
    }
}
