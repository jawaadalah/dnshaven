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
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private TextView statusLine, counters, updateInfo, checkResult;
    private Button toggleBtn;
    private ProgressBar progress;
    private SharedPreferences prefs;
    private final Map<String, CheckBox> listChecks = new LinkedHashMap<>();
    private final Handler handler = new Handler();
    private EditText nextdnsHost;
    private final Map<Integer, String> providerByRadio = new LinkedHashMap<>();
    private ChartView chart;
    private RingView ring;
    private TextView statQuery, statBlocked, statDomains, statUnique, liveDot;
    private LinearLayout recentRows;
    private final int[] qHist = new int[60];
    private final int[] bHist = new int[60];
    private long lastQ = -1, lastB = -1;
    private int lastBlockedShown = -1;
    private SplashView splash;

    private static final Map<String, String> LIST_LABELS = new LinkedHashMap<>();
    static {
        LIST_LABELS.put("standard", "Standar · ±200 rb");
        LIST_LABELS.put("full", "Full Protection · ±455 rb");
        LIST_LABELS.put("leakshield", "LeakShield ID · judol, pinjol, smishing");
        LIST_LABELS.put("replay", "ReplayShield · perekam perilaku");
        LIST_LABELS.put("cloak", "CloakShield · CNAME terselubung (±70 rb)");
        LIST_LABELS.put("pixel", "PixelShield · pelacak email (±59 rb)");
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
        c.setBackground(roundedStroke(Ui.CARD, 20, Ui.LINE));
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        c.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(14), 0, 0);
        c.setLayoutParams(lp);
        return c;
    }

    private Button primaryButton(String label, int bg, int fg) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(14.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fg);
        b.setBackground(rounded(bg, 16));
        b.setAllCaps(false);
        b.setElevation(dp(3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52));
        lp.setMargins(0, dp(12), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setTextColor(Ui.INK);
        e.setHintTextColor(Ui.MUTED);
        e.setBackground(roundedStroke(Ui.FIELD, 12, Ui.LINE));
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(10), 0, 0);
        e.setLayoutParams(lp);
        return e;
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("dnshaven", MODE_PRIVATE);
        Ui.apply(prefs.getString("theme", "pagi"));
        Strings.setLang(prefs.getString("lang", "id"));
        ListUpdater.ensureBundled(this);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Ui.BG);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        sv.addView(buildUi());
        frame.addView(sv);
        splash = new SplashView(this);
        splash.setLabel(Strings.get("loading"));
        frame.addView(splash);
        setContentView(frame);
        handler.post(ticker);
        handler.postDelayed(() -> {
            splash.stop();
            splash.animate().alpha(0f).setDuration(450).withEndAction(() -> {
                ((FrameLayout) splash.getParent()).removeView(splash);
            }).start();
        }, 2100);
    }

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            boolean on = Engine.running;
            statusLine.setText(on ? Strings.get("on") : Strings.get("off"));
            statusLine.setTextColor(on ? Ui.GREEN : Color.rgb(148, 163, 184));
            long q = Engine.queries.get(), b = Engine.blocked.get();
            counters.setText("Query " + q + "   ·   Diblokir " + b
                    + "   ·   " + Engine.store.totalDomains() + " domain"
                    + (Engine.chaff.get() > 0 ? "   ·   Umpan " + Engine.chaff.get() : "")
                    + "\n" + Engine.lastEvent);
            toggleBtn.setText(on ? Strings.get("btn_off") : Strings.get("btn_on"));
            toggleBtn.setBackground(rounded(on ? Ui.RED : Ui.SKY, 16));
            statQuery.setText(String.valueOf(q));
            statBlocked.setText(String.valueOf(b));
            statDomains.setText(String.valueOf(Engine.store.totalDomains()));
            statUnique.setText(String.valueOf(Engine.uniqueBlocked.size()));
            ring.setData(b, q);
            liveDot.setTextColor(((q + b) % 2 == 0) ? Ui.GREEN : Color.rgb(120, 220, 160));
            if (lastQ >= 0) {
                System.arraycopy(qHist, 1, qHist, 0, 59);
                System.arraycopy(bHist, 1, bHist, 0, 59);
                qHist[59] = (int) Math.min(Integer.MAX_VALUE, q - lastQ);
                bHist[59] = (int) Math.min(Integer.MAX_VALUE, b - lastB);
                chart.setData(qHist.clone(), bHist.clone());
            }
            lastQ = q; lastB = b;
            int bs;
            synchronized (Engine.blockedLog) { bs = Engine.blockedLog.size(); }
            if (bs != lastBlockedShown) { lastBlockedShown = bs; rebuildRecent(); }
            handler.postDelayed(this, 1000);
        }
    };

    private void rebuildRecent() {
        recentRows.removeAllViews();
        List<String[]> snap;
        synchronized (Engine.blockedLog) { snap = new ArrayList<>(Engine.blockedLog); }
        if (snap.isEmpty()) {
            recentRows.addView(text("—", 12.5f, Ui.MUTED, false));
            return;
        }
        int ri = 0;
        for (String[] e : snap) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            if (ri % 2 == 0) row.setBackground(rounded(Ui.FIELD, 10));
            row.setPadding(dp(10), dp(7), dp(10), dp(7));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
            rowLp.setMargins(0, 0, 0, dp(4));
            row.setLayoutParams(rowLp);
            row.addView(text("⛔ ", 11, Ui.RED, true));
            TextView d = text(e[0], 13, Ui.INK, false);
            d.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(d);
            String badgeText = e[1];
            if (e.length > 3 && !"1".equals(e[3])) badgeText = e[1] + " ×" + e[3];
            TextView badge = text(badgeText, 10.5f, Color.WHITE, true);
            badge.setBackground(rounded(Ui.BLUE, 8));
            badge.setPadding(dp(8), dp(3), dp(8), dp(3));
            row.addView(badge);
            TextView tm = text("  " + e[2], 11, Ui.MUTED, false);
            row.addView(tm);
            recentRows.addView(row);
            ri++;
        }
    }

    private TextView statPair(LinearLayout parent, String label, int accent) {
        parent.addView(text(label, 10.5f, Ui.MUTED, true));
        TextView v = text("0", 21, accent, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(8));
        parent.addView(v, lp);
        return v;
    }

    private LinearLayout buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(24));

        // ---- Header ----
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Ui.NAVY, Ui.NAVY2});
        grad.setCornerRadius(dp(24));
        header.setBackground(grad);
        header.setPadding(dp(20), dp(20), dp(20), dp(20));
        header.setElevation(dp(4));
        header.addView(text("🛡  DNSHaven", 24, Color.WHITE, true));
        TextView sub = text(Strings.get("tagline"), 12.5f, Color.rgb(176, 197, 224), false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.setMargins(0, dp(6), 0, 0);
        header.addView(sub, subLp);
        statusLine = text(Strings.get("off"), 15, Color.rgb(148, 163, 184), true);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-1, -2);
        stLp.setMargins(0, dp(16), 0, 0);
        header.addView(statusLine, stLp);
        counters = text("", 12.5f, Color.rgb(203, 216, 235), false);
        header.addView(counters);
        toggleBtn = primaryButton(Strings.get("btn_on"), Ui.SKY, Color.WHITE);
        toggleBtn.setOnClickListener(v -> toggleVpn());
        header.addView(toggleBtn);
        root.addView(header);

        // ---- Live stats ----
        LinearLayout stats = card();
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        liveDot = text("●", 13, Ui.GREEN, true);
        titleRow.addView(liveDot);
        TextView stTitle = text("  " + Strings.get("stats"), 16, Ui.INK, true);
        titleRow.addView(stTitle);
        stats.addView(titleRow);
        // ring + counters row
        LinearLayout ringRow = new LinearLayout(this);
        ringRow.setOrientation(LinearLayout.HORIZONTAL);
        ringRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rrLp = new LinearLayout.LayoutParams(-1, -2);
        rrLp.setMargins(0, dp(12), 0, 0);
        ring = new RingView(this);
        ring.setSubText(Strings.get("legend_b").split("/")[0]);
        ringRow.addView(ring, new LinearLayout.LayoutParams(dp(104), dp(104)));
        LinearLayout nums = new LinearLayout(this);
        nums.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams numLp = new LinearLayout.LayoutParams(0, -2, 1f);
        numLp.setMargins(dp(16), 0, 0, 0);
        statQuery = statPair(nums, "TOTAL QUERY", Ui.SKY);
        statBlocked = statPair(nums, Strings.get("legend_b").toUpperCase().split("/")[0].trim() + " TOTAL", Ui.RED);
        statDomains = statPair(nums, "DOMAIN DIMUAT", Ui.GREEN);
        statUnique = statPair(nums, "UNIK DIBLOKIR", Ui.SKY);
        ringRow.addView(nums, numLp);
        stats.addView(ringRow, rrLp);
        chart = new ChartView(this);
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(-1, dp(104));
        chLp.setMargins(0, dp(12), 0, 0);
        stats.addView(chart, chLp);
        LinearLayout legend = new LinearLayout(this);
        legend.setOrientation(LinearLayout.HORIZONTAL);
        legend.addView(text("■ ", 12, Ui.SKY, true));
        legend.addView(text(Strings.get("legend_q") + "    ", 12, Ui.MUTED, false));
        legend.addView(text("■ ", 12, Ui.RED, true));
        legend.addView(text(Strings.get("legend_b"), 12, Ui.MUTED, false));
        stats.addView(legend);
        TextView recTitle = text(Strings.get("recent"), 13.5f, Ui.INK, true);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(-1, -2);
        rtLp.setMargins(0, dp(12), 0, 0);
        stats.addView(recTitle, rtLp);
        recentRows = new LinearLayout(this);
        recentRows.setOrientation(LinearLayout.VERTICAL);
        stats.addView(recentRows);
        root.addView(stats);

        // ---- Lists ----
        LinearLayout lists = card();
        lists.addView(text(Strings.get("lists"), 16, Ui.INK, true));
        lists.addView(text(Strings.get("lists_sub"), 12.5f, Ui.MUTED, false));
        for (Map.Entry<String, String> e : LIST_LABELS.entrySet()) {
            CheckBox cb = new CheckBox(this);
            File f = ListUpdater.listFile(this, e.getKey());
            cb.setText(e.getValue() + (f.exists() ? "" : "  ·  belum diunduh"));
            cb.setTextSize(14);
            cb.setTextColor(Ui.INK);
            cb.setPadding(0, dp(6), 0, dp(6));
            cb.setChecked(prefs.getBoolean("list_" + e.getKey(), "standard".equals(e.getKey())));
            cb.setOnCheckedChangeListener((b, checked) ->
                    prefs.edit().putBoolean("list_" + e.getKey(), checked).apply());
            listChecks.put(e.getKey(), cb);
            lists.addView(cb);
        }
        Button update = primaryButton(Strings.get("download"), Ui.BLUE, Color.WHITE);
        update.setOnClickListener(v -> downloadSelected());
        lists.addView(update);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setVisibility(View.GONE);
        lists.addView(progress);
        updateInfo = text("", 12, Ui.MUTED, false);
        lists.addView(updateInfo);
        root.addView(lists);

        // ---- Upstream ----
        LinearLayout up = card();
        up.addView(text(Strings.get("upstream"), 16, Ui.INK, true));
        RadioGroup transportRg = new RadioGroup(this);
        transportRg.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbDoh = transportRadio("DoH · HTTPS");
        RadioButton rbDot = transportRadio("DoT · TLS 853");
        transportRg.addView(rbDoh);
        transportRg.addView(rbDot);
        boolean isDot = "dot".equals(prefs.getString("transport", "doh"));
        (isDot ? rbDot : rbDoh).setChecked(true);
        up.addView(transportRg);
        RadioGroup rg = new RadioGroup(this);
        addProvider(rg, "Cloudflare", "cloudflare");
        addProvider(rg, "Quad9", "quad9");
        addProvider(rg, "AdGuard", "adguard");
        addProvider(rg, "NextDNS — ID profil", "nextdns");
        up.addView(rg);
        nextdnsHost = field("ID profil NextDNS (mis. abc123)");
        nextdnsHost.setText(prefs.getString("nextdns_id", ""));
        up.addView(nextdnsHost);
        transportRg.setOnCheckedChangeListener((g, id) -> {
            prefs.edit().putString("transport", id == rbDot.getId() ? "dot" : "doh").apply();
            Engine.lastEvent = "Jalur upstream diatur — berlaku saat VPN dinyalakan ulang.";
        });
        rg.setOnCheckedChangeListener((g, id) -> applyProvider(id));
        root.addView(up);

        // ---- Domain check ----
        LinearLayout checkCard = card();
        checkCard.addView(text(Strings.get("check"), 16, Ui.INK, true));
        EditText domain = field("mis. doubleclick.net");
        checkCard.addView(domain);
        Button check = primaryButton(Strings.get("check_btn"), Ui.NAVY, Color.WHITE);
        check.setOnClickListener(v -> {
            String d = domain.getText().toString().trim().toLowerCase();
            if (d.isEmpty()) return;
            ensureActivityStore();
            CustomRules.Verdict verdict = Engine.rules.verdict(d);
            if (verdict == CustomRules.Verdict.ALLOW) {
                checkResult.setText("✅  " + d + " diizinkan aturan kustommu.");
                checkResult.setTextColor(Color.rgb(22, 163, 74));
                return;
            }
            if (verdict == CustomRules.Verdict.BLOCK) {
                checkResult.setText("⛔  " + d + " diblokir aturan kustommu.");
                checkResult.setTextColor(Ui.RED);
                return;
            }
            String hit = Engine.store.blockingList(d);
            checkResult.setText(hit != null
                    ? "⛔  " + d + " diblokir oleh list: " + hit
                    : "✅  " + d + " tidak diblokir list yang aktif/terunduh.");
            checkResult.setTextColor(hit != null ? Ui.RED : Color.rgb(22, 163, 74));
        });
        checkCard.addView(check);
        checkResult = text("", 13, Ui.MUTED, false);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(-1, -2);
        crLp.setMargins(0, dp(10), 0, 0);
        checkCard.addView(checkResult, crLp);
        root.addView(checkCard);

        // ---- Custom rules ----
        LinearLayout rulesCard = card();
        rulesCard.addView(text(Strings.get("rules"), 16, Ui.INK, true));
        rulesCard.addView(text("domain.com = blokir (+subdomain) · *.domain.com = subdomain saja · !domain.com = izinkan (mengalahkan semua list).", 12.5f, Ui.MUTED, false));
        EditText rulesEdit = new EditText(this);
        rulesEdit.setTextSize(13);
        rulesEdit.setTextColor(Ui.INK);
        rulesEdit.setGravity(Gravity.TOP);
        rulesEdit.setBackground(roundedStroke(Ui.FIELD, 12, Ui.LINE));
        rulesEdit.setPadding(dp(14), dp(10), dp(14), dp(10));
        rulesEdit.setMinLines(3);
        rulesEdit.setText(readText(new File(getFilesDir(), "custom-rules.txt")));
        LinearLayout.LayoutParams reLp = new LinearLayout.LayoutParams(-1, -2);
        reLp.setMargins(0, dp(10), 0, 0);
        rulesCard.addView(rulesEdit, reLp);
        Button saveRules = primaryButton(Strings.get("save"), Ui.BLUE, Color.WHITE);
        saveRules.setOnClickListener(v -> {
            writeText(new File(getFilesDir(), "custom-rules.txt"), rulesEdit.getText().toString());
            Engine.rules = CustomRules.load(new File(getFilesDir(), "custom-rules.txt"));
            Engine.lastEvent = "Aturan kustom disimpan: " + Engine.rules.size() + " aturan.";
        });
        rulesCard.addView(saveRules);
        root.addView(rulesCard);

        // ---- Advanced ----
        LinearLayout adv = card();
        adv.addView(text(Strings.get("advanced"), 16, Ui.INK, true));
        CheckBox ctxAuto = new CheckBox(this);
        ctxAuto.setText("Profil konteks otomatis (WiFi=Kerja · Seluler=Hemat · Lainnya=Panic)");
        ctxAuto.setTextSize(13.5f);
        ctxAuto.setTextColor(Ui.INK);
        ctxAuto.setChecked(prefs.getBoolean("context_auto", false));
        ctxAuto.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean("context_auto", c).apply());
        adv.addView(ctxAuto);
        CheckBox chaffBox = new CheckBox(this);
        chaffBox.setText("Query umpan eksperimental (biaya baterai/kuota)");
        chaffBox.setTextSize(13.5f);
        chaffBox.setTextColor(Ui.INK);
        chaffBox.setChecked(prefs.getBoolean("chaff", false));
        chaffBox.setOnCheckedChangeListener((b, c) -> prefs.edit().putBoolean("chaff", c).apply());
        adv.addView(chaffBox);
        adv.addView(text("Pengecualian per aplikasi — nama paket, pisahkan koma:", 12.5f, Ui.MUTED, false));
        EditText pkgEdit = field("mis. com.bca, com.gojek.app");
        pkgEdit.setText(prefs.getString("perapp_packages", ""));
        adv.addView(pkgEdit);
        RadioGroup pkgMode = new RadioGroup(this);
        pkgMode.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton pmEx = transportRadio("Kecualikan");
        RadioButton pmOnly = transportRadio("Hanya ini");
        pkgMode.addView(pmEx);
        pkgMode.addView(pmOnly);
        ("only".equals(prefs.getString("perapp_mode", "exclude")) ? pmOnly : pmEx).setChecked(true);
        adv.addView(pkgMode);
        Button saveAdv = primaryButton(Strings.get("save"), Ui.NAVY, Color.WHITE);
        saveAdv.setOnClickListener(v -> {
            prefs.edit()
                    .putString("perapp_packages", pkgEdit.getText().toString().trim())
                    .putString("perapp_mode", pmOnly.isChecked() ? "only" : "exclude")
                    .apply();
            Engine.lastEvent = "Pengaturan lanjutan disimpan.";
        });
        adv.addView(saveAdv);
        root.addView(adv);

        // ---- Self test ----
        LinearLayout testCard = card();
        testCard.addView(text(Strings.get("test"), 16, Ui.INK, true));
        Button runTest = primaryButton(Strings.get("test_btn"), Ui.SKY, Color.WHITE);
        TextView testResult = text("", 13, Ui.INK, false);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-1, -2);
        trLp.setMargins(0, dp(10), 0, 0);
        runTest.setOnClickListener(v -> runSelfTest(testResult));
        testCard.addView(runTest);
        testCard.addView(testResult, trLp);
        root.addView(testCard);

        // ---- Appearance & language ----
        LinearLayout settings = card();
        settings.addView(text(Strings.get("settings"), 16, Ui.INK, true));
        RadioGroup themeRg = new RadioGroup(this);
        themeRg.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton tDay = transportRadio("☀  " + Strings.get("theme_day"));
        RadioButton tNight = transportRadio("☾  " + Strings.get("theme_night"));
        themeRg.addView(tDay);
        themeRg.addView(tNight);
        ("malam".equals(prefs.getString("theme", "pagi")) ? tNight : tDay).setChecked(true);
        themeRg.setOnCheckedChangeListener((g, id) -> {
            String t = id == tNight.getId() ? "malam" : "pagi";
            if (!t.equals(prefs.getString("theme", "pagi"))) {
                prefs.edit().putString("theme", t).apply();
                recreate();
            }
        });
        settings.addView(themeRg);
        Spinner langSpinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, Strings.LANG_NAMES);
        langSpinner.setAdapter(adapter);
        String cur = prefs.getString("lang", "id");
        for (int i = 0; i < Strings.LANG_CODES.length; i++) {
            if (Strings.LANG_CODES[i].equals(cur)) langSpinner.setSelection(i);
        }
        langSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                String code = Strings.LANG_CODES[pos];
                if (!code.equals(prefs.getString("lang", "id"))) {
                    prefs.edit().putString("lang", code).apply();
                    recreate();
                }
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(-1, -2);
        spLp.setMargins(0, dp(8), 0, 0);
        settings.addView(langSpinner, spLp);
        root.addView(settings);

        TextView foot = text("DNSHaven v1.3.2 · github.com/jawaadalah/dnshaven", 11, Ui.MUTED, false);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(-1, -2);
        fLp.setMargins(0, dp(18), 0, 0);
        root.addView(foot, fLp);
        return root;
    }

    private RadioButton transportRadio(String label) {
        RadioButton rb = new RadioButton(this);
        rb.setText(label);
        rb.setTextSize(14);
        rb.setTextColor(Ui.INK);
        rb.setId(View.generateViewId());
        rb.setPadding(0, dp(6), dp(18), dp(6));
        return rb;
    }

    private void addProvider(RadioGroup rg, String label, String key) {
        RadioButton rb = new RadioButton(this);
        rb.setText(label);
        rb.setTextSize(14);
        rb.setTextColor(Ui.INK);
        rb.setPadding(0, dp(5), 0, dp(5));
        rb.setId(View.generateViewId());
        providerByRadio.put(rb.getId(), key);
        rb.setChecked(key.equals(prefs.getString("provider", "cloudflare")));
        rg.addView(rb);
    }

    private void applyProvider(int radioId) {
        String key = providerByRadio.get(radioId);
        if (key == null) return;
        String id = nextdnsHost.getText().toString().trim();
        prefs.edit().putString("provider", key).putString("nextdns_id", id).apply();
        Engine.lastEvent = "Provider diatur: " + key + (Engine.running ? " (berlaku saat VPN dinyalakan ulang)" : "");
    }

    private void ensureActivityStore() {
        Engine.rules = CustomRules.load(new File(getFilesDir(), "custom-rules.txt"));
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

    private String readText(File f) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } catch (Exception e) { return ""; }
    }

    private void writeText(File f, String content) {
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
            out.write(content.getBytes("UTF-8"));
        } catch (Exception ignored) { }
    }

    private byte[] dohQuery(String name, int qtype) {
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection)
                    new java.net.URL("https://dns.cloudflare.com/dns-query").openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(6000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/dns-message");
            c.setRequestProperty("Accept", "application/dns-message");
            c.setDoOutput(true);
            byte[] q = DnsCore.buildQuery(name, qtype, (int) (Math.random() * 60000) + 1);
            try (java.io.OutputStream os = c.getOutputStream()) { os.write(q); }
            if (c.getResponseCode() != 200) return null;
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (Exception e) { return null; }
    }

    private void runSelfTest(TextView out) {
        out.setText("Menjalankan tes...");
        new Thread(() -> {
            StringBuilder sb = new StringBuilder();
            int score = 0;
            if (!Engine.running) {
                sb.append("• Jalur: VPN mati — nyalakan perlindungan dulu.\n");
            } else {
                String transport = prefs.getString("transport", "doh");
                sb.append("✓ Jalur terenkripsi aktif: ").append("dot".equals(transport) ? "DoT (TLS 853)" : "DoH (HTTPS)")
                        .append(" · provider ").append(prefs.getString("provider", "cloudflare")).append("\n");
                score += 25;
            }
            ensureActivityStore();
            if (Engine.store.blockingList("doubleclick.net") != null) {
                sb.append("✓ Pemblokiran bekerja: doubleclick.net tertahan.\n");
                score += 25;
            } else {
                sb.append("✗ doubleclick.net tidak tertahan — list belum termuat?\n");
            }
            byte[] fail = dohQuery("fail.dnssec.works", 1);
            byte[] good = dohQuery("dnssec.works", 1);
            if (fail != null && good != null && (fail[3] & 0x0F) == 2 && (good[3] & 0x0F) == 0) {
                sb.append("✓ DNSSEC tervalidasi upstream.\n");
                score += 25;
            } else if (fail == null || good == null) {
                sb.append("• DNSSEC: jaringan tes tidak terjangkau.\n");
            } else {
                sb.append("✗ DNSSEC: upstream tidak menolak domain rusak.\n");
            }
            byte[] who = dohQuery("whoami.ds.akahelp.net", 16);
            String txt = who != null ? DnsCore.firstTxtRecord(who, who.length) : null;
            if (txt == null) {
                sb.append("• ECS: hasil whoami tidak tersedia.\n");
            } else if (txt.contains("ecs") && !txt.contains("/0")) {
                sb.append("⚠ ECS terlihat oleh resolver: ").append(txt.trim()).append("\n");
                score += 10;
            } else {
                sb.append("✓ ECS tidak diteruskan.\n");
                score += 25;
            }
            sb.append("\nSkor privasi sesi ini: ").append(score).append("/100");
            String result = sb.toString();
            runOnUiThread(() -> out.setText(result));
        }, "dnshaven-selftest").start();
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
        if (splash != null) splash.stop();
        super.onDestroy();
    }
}
