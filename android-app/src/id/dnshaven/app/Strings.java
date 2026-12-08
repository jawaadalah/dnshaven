package id.dnshaven.app;

import java.util.HashMap;
import java.util.Map;

/** Global UI strings. Language order: id, en, es, hi, ar, zh, pt, ru, ja, de.
 *  Indonesian is the home language; English is the fallback. */
public final class Strings {
    public static final String[] LANG_CODES = {"id", "en", "es", "hi", "ar", "zh", "pt", "ru", "ja", "de"};
    public static final String[] LANG_NAMES = {"Bahasa Indonesia", "English", "Español", "हिन्दी",
            "العربية", "中文", "Português", "Русский", "日本語", "Deutsch"};
    private static int idx = 0;
    private static final Map<String, String[]> T = new HashMap<>();

    private static void p(String key, String... vals) { T.put(key, vals); }

    static {
        p("tagline",
          "DNS pribadi tanpa log — list dari repo dnshaven milikmu.",
          "Your private no-log DNS — lists from your own dnshaven repo.",
          "Tu DNS privado sin registros — listas de tu propio repo dnshaven.",
          "आपका निजी नो-लॉग DNS — आपके अपने dnshaven रिपो से सूचियाँ।",
          "DNS خاص بك بدون سجلات — قوائم من مستودع dnshaven الخاص بك.",
          "您的私人无日志 DNS — 列表来自您自己的 dnshaven 仓库。",
          "Seu DNS privado sem logs — listas do seu próprio repo dnshaven.",
          "Ваш личный DNS без логов — списки из вашего репозитория dnshaven.",
          "あなたのプライベートなノーログDNS — 自分のdnshavenリポジトリからのリスト。",
          "Dein privates DNS ohne Logs — Listen aus deinem eigenen dnshaven-Repo.");
        p("on", "●  Aktif — kamu terlindungi", "●  Active — you are protected", "●  Activo — estás protegido",
          "●  सक्रिय — आप सुरक्षित हैं", "●  نشط — أنت محمي", "●  已启用 — 您受到保护",
          "●  Ativo — você está protegido", "●  Активно — вы защищены", "●  有効 — 保護されています",
          "●  Aktiv — du bist geschützt");
        p("off", "○  Nonaktif", "○  Off", "○  Desactivado", "○  बंद", "○  متوقف", "○  已关闭",
          "○  Desligado", "○  Выключено", "○  オフ", "○  Aus");
        p("btn_on", "Nyalakan Perlindungan", "Turn Protection On", "Activar protección", "सुरक्षा चालू करें",
          "تشغيل الحماية", "开启保护", "Ativar proteção", "Включить защиту", "保護をオンにする", "Schutz einschalten");
        p("btn_off", "Matikan Perlindungan", "Turn Protection Off", "Desactivar protección", "सुरक्षा बंद करें",
          "إيقاف الحماية", "关闭保护", "Desativar proteção", "Выключить защиту", "保護をオフにする", "Schutz ausschalten");
        p("stats", "Statistik Live", "Live Statistics", "Estadísticas en vivo", "लाइव आँकड़े", "إحصائيات مباشرة",
          "实时统计", "Estatísticas ao vivo", "Статистика в реальном времени", "ライブ統計", "Live-Statistiken");
        p("legend_q", "Query/detik", "Queries/sec", "Consultas/s", "क्वेरी/सेकंड", "استعلام/ثانية", "查询/秒",
          "Consultas/s", "Запросов/с", "クエリ/秒", "Anfragen/Sek.");
        p("legend_b", "Diblokir/detik", "Blocked/sec", "Bloqueados/s", "ब्लॉक/सेकंड", "محظور/ثانية", "拦截/秒",
          "Bloqueados/s", "Блоковок/с", "ブロック/秒", "Blockiert/Sek.");
        p("recent", "Terakhir diblokir", "Recently blocked", "Bloqueados recientemente", "हाल में ब्लॉक किए गए",
          "تم حظره مؤخرًا", "最近拦截", "Bloqueados recentemente", "Недавно заблокировано", "最近ブロック", "Zuletzt blockiert");
        p("lists", "List Perlindungan", "Protection Lists", "Listas de protección", "सुरक्षा सूचियाँ", "قوائم الحماية",
          "保护列表", "Listas de proteção", "Списки защиты", "保護リスト", "Schutzlisten");
        p("lists_sub", "Centang list yang dipakai, lalu unduh yang belum ada.",
          "Tick the lists to use, then download the missing ones.",
          "Marca las listas a usar y descarga las que falten.",
          "उपयोग की जाने वाली सूचियाँ चुनें, फिर गायब डाउनलोड करें।",
          "حدد القوائم للاستخدام، ثم نزّل الناقص منها.",
          "勾选要使用的列表，然后下载缺失的。",
          "Marque as listas a usar e baixe as que faltam.",
          "Отметьте нужные списки и скачайте недостающие.",
          "使用するリストにチェックし、不足分をダウンロード。",
          "Listen auswählen und fehlende herunterladen.");
        p("download", "Unduh / Perbarui List", "Download / Update Lists", "Descargar / Actualizar listas",
          "सूचियाँ डाउनलोड / अपडेट करें", "تنزيل / تحديث القوائم", "下载 / 更新列表",
          "Baixar / Atualizar listas", "Скачать / Обновить списки", "リストをダウンロード / 更新", "Listen laden / aktualisieren");
        p("upstream", "Upstream Terenkripsi", "Encrypted Upstream", "Upstream cifrado", "एन्क्रिप्टेड अपस्ट्रीम",
          "الخادم المشفر", "加密上游", "Upstream criptografado", "Зашифрованный апстрим", "暗号化アップストリーム",
          "Verschlüsselter Upstream");
        p("check", "Cek Domain", "Check Domain", "Comprobar dominio", "डोमेन जाँचें", "فحص النطاق", "检查域名",
          "Verificar domínio", "Проверить домен", "ドメイン確認", "Domain prüfen");
        p("check_btn", "Cek Sekarang", "Check Now", "Comprobar ahora", "अभी जाँचें", "افحص الآن", "立即检查",
          "Verificar agora", "Проверить", "今すぐ確認", "Jetzt prüfen");
        p("rules", "Aturan Kustom", "Custom Rules", "Reglas personalizadas", "कस्टम नियम", "قواعد مخصصة",
          "自定义规则", "Regras personalizadas", "Свои правила", "カスタムルール", "Eigene Regeln");
        p("save", "Simpan", "Save", "Guardar", "सहेजें", "حفظ", "保存", "Salvar", "Сохранить", "保存", "Speichern");
        p("advanced", "Privasi Lanjutan", "Advanced Privacy", "Privacidad avanzada", "उन्नत गोपनीयता", "خصوصية متقدمة",
          "高级隐私", "Privacidade avançada", "Расширенная приватность", "高度なプライバシー", "Erweiterte Privatsphäre");
        p("test", "Tes Privasi", "Privacy Test", "Prueba de privacidad", "गोपनीयता परीक्षण", "اختبار الخصوصية",
          "隐私测试", "Teste de privacidade", "Тест приватности", "プライバシーテスト", "Privatsphäre-Test");
        p("test_btn", "Jalankan Tes Privasi", "Run Privacy Test", "Ejecutar prueba", "परीक्षण चलाएँ", "تشغيل الاختبار",
          "运行隐私测试", "Executar teste", "Запустить тест", "テストを実行", "Test starten");
        p("settings", "Tampilan & Bahasa", "Appearance & Language", "Apariencia e idioma", "रूप और भाषा",
          "المظهر واللغة", "外观与语言", "Aparência e idioma", "Внешний вид и язык", "表示と言語", "Design & Sprache");
        p("theme_day", "Pagi (terang)", "Morning (light)", "Mañana (claro)", "सुबह (हल्का)", "صباح (فاتح)",
          "早晨（浅色）", "Manhã (claro)", "Утро (светлая)", "朝（ライト）", "Morgen (hell)");
        p("theme_night", "Malam (gelap)", "Night (dark)", "Noche (oscuro)", "रात (गहरा)", "ليل (داكن)",
          "夜晚（深色）", "Noite (escuro)", "Ночь (тёмная)", "夜（ダーク）", "Nacht (dunkel)");
        p("loading", "Menanam akar perlindungan...", "Planting protection roots...", "Plantando raíces de protección...",
          "सुरक्षा की जड़ें लगा रहे हैं...", "جارٍ غرس جذور الحماية...", "正在种下保护之根...",
          "Plantando raízes de proteção...", "Сажаем корни защиты...", "保護の根を植えています...",
          "Schutzwurzeln werden gepflanzt...");
    }

    public static void setLang(String code) {
        for (int i = 0; i < LANG_CODES.length; i++) {
            if (LANG_CODES[i].equals(code)) { idx = i; return; }
        }
        idx = 1;
    }

    public static String get(String key) {
        String[] vals = T.get(key);
        if (vals == null) return key;
        if (idx < vals.length && vals[idx] != null) return vals[idx];
        return vals[1];
    }

    private Strings() {}
}
