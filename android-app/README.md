# DNSHaven Android App

The full-stack companion to the DNSHaven lists: a no-root Android DNS
filter (Java, zero dependencies) that runs **this repository's own
lists** on the device itself.

- VPN-service DNS filter: queries are checked against the loaded
  DNSHaven lists on-device; blocked domains get NXDOMAIN.
- Clean queries are forwarded over **DNS-over-HTTPS** (Cloudflare,
  Quad9, AdGuard, or your own NextDNS profile ID), with a protected
  UDP fallback. The app exempts itself from its own tunnel.
- **No query log** — counters live in memory for the session only.
- Lists: bundled standard list works offline out of the box; Full
  Protection, LeakShield ID, ReplayShield and the five compiled
  profiles download from this repo's raw URLs and refresh on demand.
- Built-in domain checker (which list blocks this domain?).

## Build

No Gradle: `build.sh` drives aapt2 → javac → d8 → zipalign →
apksigner with a local Android SDK (build-tools 34, platform 34,
JDK 17). Before building, refresh the bundled list:

```bash
cp ../lists/blocklist.txt assets/blocklist-standard.txt
./build.sh   # produces "dnshaven v1.0.0.apk"
```

The pure-Java DNS core (`DnsCore`, `BlocklistStore`) is desktop
tested: `tests/TestCore.java` (13 checks, incl. loading the real
standard list and NXDOMAIN/packet construction).

## Optimizations (v1.0.1)

- **Compact memory model**: lists are stored as sorted 64-bit FNV-1a
  domain-hash arrays (binary search) instead of String sets — the
  1.14M-domain panic profile loads in ~0.6 s and needs ~9 MB instead
  of ~100 MB. Verified in the desktop test suite (19 checks).
- **Response cache**: upstream answers are cached per domain+qtype
  for their DNS TTL (max 1 h, 1024 entries, memory only) — repeat
  queries never leave the device.
- **DoH connection reuse**: one shared protected socket factory, so
  TLS sessions to the upstream are pooled instead of a fresh
  handshake per query (battery + latency).

## Honest limits (v1.0.x)

- Covers the system resolver path (the overwhelming majority of apps
  and browsers). Apps with their own hardcoded encrypted DNS can
  bypass any DNS-level filter.
- Android allows one VPN at a time: while DNSHaven runs, other VPN
  apps and Private DNS are superseded by it.
