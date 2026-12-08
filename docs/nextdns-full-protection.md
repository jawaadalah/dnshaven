# NextDNS — Full Protection checklist

NextDNS cannot import this repo's list URLs, but every Full Protection
idea in DNSHaven maps to a NextDNS setting. Apply this checklist in
**my.nextdns.io** for the profile used by your phone
(Indonesian summary at the bottom):

## Security tab — all ON
- AI-Driven Threat Detection
- Google Safe Browsing
- Cryptojacking Protection
- DNS Rebinding Protection
- IDN Homograph Attacks Protection
- Typosquatting Protection
- Domain Generation Algorithms (DGAs) Protection
- Block Newly Registered Domains (NRDs)
- Block Parked Domains
- Block Bypass Methods (stops apps dodging your DNS via their own DoH/VPN)

## Privacy tab
- Block Disguised Third-Party Trackers — ON
- Allow Affiliate & Tracking URLs — **OFF** (stricter; affiliate links
  that rely on tracker redirects may need the allowlist)
- Native Tracking Protection — enable **Samsung** (your phone), plus
  Apple, Xiaomi, Windows, Huawei, Amazon Alexa / FireTV, LG WebOS,
  Roku, Sonos if you own those devices
- Blocklists — enable the three AdGuard lists this repo is built from
  (AdGuard DNS filter, AdGuard Mobile Ads filter, AdGuard Tracking
  Protection filter) and, closest to the Full tier, **HaGeZi — Multi PRO**

## Settings tab
- Logs — **OFF** entirely (or retention 1 hour + a no-log region if you
  want short-lived debugging)
- Anonymize EDNS Client Subnet — ON (your IP is not forwarded upstream)
- Cache Boost — ON is fine; it is NextDNS-side caching, not tracking
- Enable DNSSEC — ON (via the profile's resolvers)

## Phone side (Android)
- Settings → Network → Private DNS → enter your NextDNS hostname
  (`xxxxxx.dns.nextdns.io`) — this encrypts queries (DoT) so your
  carrier/Wi-Fi cannot read or log them either.

---

Ringkasan Bahasa Indonesia: aktifkan semua proteksi di tab Security,
matikan "Allow Affiliate & Tracking URLs", nyalakan Native Tracking
Protection untuk Samsung, pilih blocklist AdGuard + HaGeZi Multi PRO,
matikan Logs, nyalakan Anonymize EDNS Client Subnet, dan pakai Private
DNS di HP agar query terenkripsi dan tidak bisa dicatat operator/Wi-Fi.
