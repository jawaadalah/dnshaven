package id.dnshaven.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import java.net.URL;

public class DnsVpnService extends VpnService {
    public static final String ACTION_STOP = "id.dnshaven.app.STOP";
    private ParcelFileDescriptor tun;
    private volatile boolean alive;
    private ExecutorService pool;
    private FileOutputStream tunOut;
    private final Object writeLock = new Object();
    private String dohUrl = "https://dns.cloudflare.com/dns-query";
    private volatile boolean dohBroken = false;
    private ProtectingFactory dohFactory;   // shared -> TLS connections get pooled/reused
    private final java.util.Map<String, CacheEntry> cache = new java.util.LinkedHashMap<>(256, 0.75f, true);

    private static final class CacheEntry {
        final byte[] response; final long expiry;
        CacheEntry(byte[] r, long e) { response = r; expiry = e; }
    }

    private byte[] cacheGet(String key, int id) {
        synchronized (cache) {
            CacheEntry e = cache.get(key);
            if (e == null) return null;
            if (System.currentTimeMillis() > e.expiry) { cache.remove(key); return null; }
            byte[] copy = e.response.clone();
            copy[0] = (byte) (id >> 8); copy[1] = (byte) id;
            return copy;
        }
    }

    private void cachePut(String key, byte[] response) {
        int ttl = DnsCore.minTtl(response, response.length);
        if (ttl <= 0) return;
        if (ttl > 3600) ttl = 3600;
        synchronized (cache) {
            if (cache.size() > 1024) {
                java.util.Iterator<String> it = cache.keySet().iterator();
                for (int i = 0; i < 256 && it.hasNext(); i++) { it.next(); it.remove(); }
            }
            cache.put(key, new CacheEntry(response.clone(), System.currentTimeMillis() + ttl * 1000L));
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            shutdown();
            return START_NOT_STICKY;
        }
        if (alive) return START_STICKY;
        SharedPreferences p = getSharedPreferences("dnshaven", MODE_PRIVATE);
        dohUrl = p.getString("doh_url", dohUrl);
        startForeground(1, buildNotification("Memuat list..."));
        new Thread(this::runEngine, "dnshaven-engine").start();
        return START_STICKY;
    }

    private Notification buildNotification(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel("dnshaven") == null) {
            nm.createNotificationChannel(new NotificationChannel("dnshaven", "DNSHaven", NotificationManager.IMPORTANCE_LOW));
        }
        return new Notification.Builder(this, "dnshaven")
                .setContentTitle("DNSHaven aktif")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setOngoing(true)
                .build();
    }

    private void runEngine() {
        try {
            // (Re)load selected lists
            BlocklistStore store = new BlocklistStore();
            ListUpdater.ensureBundled(this);
            SharedPreferences p = getSharedPreferences("dnshaven", MODE_PRIVATE);
            for (String key : ListUpdater.FILES.keySet()) {
                if (!p.getBoolean("list_" + key, "standard".equals(key))) continue;
                File f = ListUpdater.listFile(this, key);
                if (f.exists()) store.loadFile(key, f);
            }
            Engine.store = store;
            Builder b = new Builder();
            b.setSession("DNSHaven");
            b.addAddress("172.31.255.1", 32);
            b.addDnsServer("172.31.255.2");
            b.addRoute("172.31.255.2", 32);
            b.setBlocking(true);
            try { b.addDisallowedApplication(getPackageName()); } catch (Exception ignored) { }
            tun = b.establish();
            if (tun == null) { Engine.lastEvent = "Gagal membuat VPN."; shutdown(); return; }
            alive = true;
            Engine.running = true;
            Engine.lastEvent = "Aktif — " + store.totalDomains() + " domain dimuat.";
            startForeground(1, buildNotification(Engine.lastEvent));
            pool = Executors.newCachedThreadPool();
            FileInputStream in = new FileInputStream(tun.getFileDescriptor());
            tunOut = new FileOutputStream(tun.getFileDescriptor());
            byte[] buf = new byte[32767];
            while (alive) {
                int n = in.read(buf);
                if (n <= 0) break;
                byte[] pkt = new byte[n];
                System.arraycopy(buf, 0, pkt, 0, n);
                pool.execute(() -> handlePacket(pkt));
            }
        } catch (Exception e) {
            if (alive) Engine.lastEvent = "Berhenti: " + e.getMessage();
        } finally {
            Engine.running = false;
        }
    }

    private void handlePacket(byte[] pkt) {
        int off = DnsCore.udpPayloadOffset(pkt, pkt.length);
        if (off < 0) return;
        int dport = DnsCore.u16(pkt, (pkt[0] & 0x0F) * 4 + 2);
        if (dport != 53) return;
        int dnsLen = pkt.length - off;
        byte[] query = new byte[dnsLen];
        System.arraycopy(pkt, off, query, 0, dnsLen);
        String name = DnsCore.queryName(query, dnsLen);
        if (name == null) return;
        Engine.queries.incrementAndGet();
        String blocker = Engine.store.blockingList(name);
        if (blocker != null) {
            Engine.blocked.incrementAndGet();
            byte[] nx = DnsCore.buildNxdomain(query, dnsLen);
            if (nx != null) writeBack(pkt, nx);
            return;
        }
        int qtype = dnsLen >= 4 ? DnsCore.u16(query, dnsLen - 4) : 1;
        String cacheKey = name + "/" + qtype;
        int qid = DnsCore.u16(query, 0);
        byte[] cached = cacheGet(cacheKey, qid);
        if (cached != null) { writeBack(pkt, cached); return; }
        byte[] response = forward(query);
        if (response != null) {
            cachePut(cacheKey, response);
            writeBack(pkt, response);
        }
    }

    private void writeBack(byte[] reqPkt, byte[] dnsPayload) {
        try {
            byte[] resp = DnsCore.buildUdpResponse(reqPkt, reqPkt.length, dnsPayload);
            synchronized (writeLock) { tunOut.write(resp); tunOut.flush(); }
        } catch (Exception ignored) { }
    }

    /** Forward a query via DoH (protected socket), falling back to protected UDP. */
    private byte[] forward(byte[] query) {
        if (!dohBroken) {
            try {
                if (dohFactory == null) dohFactory = new ProtectingFactory(this);
                HttpsURLConnection c = (HttpsURLConnection) new URL(dohUrl).openConnection();
                c.setSSLSocketFactory(dohFactory);
                c.setConnectTimeout(4000);
                c.setReadTimeout(4000);
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/dns-message");
                c.setRequestProperty("Accept", "application/dns-message");
                c.setDoOutput(true);
                try (OutputStream os = c.getOutputStream()) { os.write(query); }
                if (c.getResponseCode() == 200) {
                    try (InputStream in = c.getInputStream()) {
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                        return bos.toByteArray();
                    }
                }
                dohBroken = true;
                Engine.lastEvent = "DoH bermasalah — cadangan UDP dipakai sesi ini.";
            } catch (Exception e) {
                dohBroken = true;
                Engine.lastEvent = "DoH gagal (" + e.getClass().getSimpleName() + ") — cadangan UDP dipakai.";
            }
        }
        try (DatagramSocket s = new DatagramSocket()) {
            protect(s);
            s.setSoTimeout(3000);
            s.connect(InetAddress.getByName("1.1.1.1"), 53);
            s.send(new DatagramPacket(query, query.length));
            byte[] buf = new byte[4096];
            DatagramPacket r = new DatagramPacket(buf, buf.length);
            s.receive(r);
            byte[] out = new byte[r.getLength()];
            System.arraycopy(buf, 0, out, 0, r.getLength());
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** SSLSocketFactory whose underlying sockets bypass the VPN via protect(). */
    static final class ProtectingFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;
        private final VpnService svc;
        ProtectingFactory(VpnService svc) throws Exception {
            this.svc = svc;
            this.delegate = SSLContext.getDefault().getSocketFactory();
        }
        @Override public String[] getDefaultCipherSuites() { return delegate.getDefaultCipherSuites(); }
        @Override public String[] getSupportedCipherSuites() { return delegate.getSupportedCipherSuites(); }
        @Override public Socket createSocket() throws java.io.IOException {
            Socket s = new Socket();
            svc.protect(s);
            return s;
        }
        @Override public Socket createSocket(String host, int port) throws java.io.IOException {
            Socket s = createSocket();
            s.connect(new InetSocketAddress(host, port), 4000);
            return delegate.createSocket(s, host, port, true);
        }
        @Override public Socket createSocket(String host, int port, InetAddress local, int localPort) throws java.io.IOException {
            Socket s = createSocket(host, port);
            return s;
        }
        @Override public Socket createSocket(InetAddress host, int port) throws java.io.IOException {
            return createSocket(host.getHostAddress(), port);
        }
        @Override public Socket createSocket(InetAddress address, int port, InetAddress local, int localPort) throws java.io.IOException {
            return createSocket(address.getHostAddress(), port);
        }
        @Override public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws java.io.IOException {
            return delegate.createSocket(s, host, port, autoClose);
        }
    }

    private void shutdown() {
        alive = false;
        Engine.running = false;
        try { if (tun != null) tun.close(); } catch (Exception ignored) { }
        if (pool != null) pool.shutdownNow();
        stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() { shutdown(); super.onDestroy(); }
    @Override public void onRevoke() { shutdown(); super.onRevoke(); }
}
