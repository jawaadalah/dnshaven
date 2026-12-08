package id.dnshaven.app;

/** Provider endpoint table for DoH and DoT upstreams (pure, testable). */
public final class UpstreamConfig {
    public final String dohUrl;    // null when transport is DoT
    public final String dotHost;   // TLS hostname (SNI + certificate name)
    public final String dotIp;     // may be null -> resolve dotHost

    private UpstreamConfig(String dohUrl, String dotHost, String dotIp) {
        this.dohUrl = dohUrl;
        this.dotHost = dotHost;
        this.dotIp = dotIp;
    }

    public static UpstreamConfig resolve(String transport, String provider, String nextdnsId) {
        boolean dot = "dot".equals(transport);
        switch (provider == null ? "cloudflare" : provider) {
            case "quad9":
                return dot ? new UpstreamConfig(null, "dns.quad9.net", "9.9.9.9")
                           : new UpstreamConfig("https://dns.quad9.net/dns-query", null, null);
            case "adguard":
                return dot ? new UpstreamConfig(null, "dns.adguard-dns.com", "94.140.14.14")
                           : new UpstreamConfig("https://dns.adguard-dns.com/dns-query", null, null);
            case "nextdns": {
                String id = nextdnsId == null ? "" : nextdnsId.trim();
                if (id.isEmpty()) return resolve(transport, "cloudflare", "");
                return dot ? new UpstreamConfig(null, id + ".dns.nextdns.io", null)
                           : new UpstreamConfig("https://dns.nextdns.io/" + id, null, null);
            }
            default: // cloudflare
                return dot ? new UpstreamConfig(null, "one.one.one.one", "1.1.1.1")
                           : new UpstreamConfig("https://dns.cloudflare.com/dns-query", null, null);
        }
    }

    private UpstreamConfig() { this(null, null, null); }
}
