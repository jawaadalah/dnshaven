<div align="center">
  <img src="assets/logo.png?v=1" width="280" alt="DNSHaven logo">
  <h1>DNSHaven</h1>
  <p>Your own DNS blocklist, built daily on GitHub from the AdGuard DNS, Mobile Ads, and Tracking Protection filters — deduplicated, exception-aware, and safe for DNS-level blocking.</p>
  <p>
    <img src="https://img.shields.io/badge/version-1.3.0-0A1931?style=for-the-badge&labelColor=FF7A00" alt="version">
    <img src="https://img.shields.io/badge/python-3.12-0A1931?style=for-the-badge&labelColor=FF7A00&logo=python&logoColor=white" alt="python">
    <img src="https://img.shields.io/badge/license-MIT-0A1931?style=for-the-badge&labelColor=FF7A00" alt="license">
    <img src="https://img.shields.io/badge/by-Kontenlaris%20Studio-0A1931?style=for-the-badge&labelColor=FF7A00" alt="by Kontenlaris Studio">
  </p>
</div>

## What this is

DNSHaven compiles three upstream AdGuard filter lists into clean,
DNS-ready blocklists in **your own repository** — no hosted dashboard,
no account, no cookies, and no visitor IP logs for the list owner
(GitHub does not share fetcher IPs with repository owners).

Current build: see [`lists/stats.json`](lists/stats.json) for the live
domain count and per-source numbers, and
[`docs/protection-report.md`](docs/protection-report.md) for the latest
privacy audit (safe-domain check + tracker coverage).

## Two tiers

| Tier | Domains | What is in it |
| --- | --- | --- |
| **Standard** | ~200k | AdGuard DNS + Mobile Ads + Tracking Protection — light, near-zero breakage |
| **Full Protection** | ~444k | Standard **plus** HaGeZi Multi PRO, every HaGeZi native device-tracker list (Samsung, Xiaomi, Apple, Huawei, Oppo/Realme, Vivo, LG WebOS, Roku, Amazon, Windows/Office, TikTok), fake-shop, popup-ads and URL-shortener protection, and the HaGeZi Threat Intelligence mini feed (malware / phishing / scam) |

Full Protection guardrails: an enforced safe list
(`data/safe_domains.txt` — search, mail, messaging, banking, e-wallets,
marketplaces, government) is stripped from **every** output even when
an upstream list contains it, and an offline audit
(`scripts/privacy_audit.py`) verifies zero safe domains are blocked
and measures known-tracker coverage on every build.

## Innovations in v1.2.0

Eight features the big list projects and hosted resolvers do not ship
as such — full detail and honest limits in
[`docs/innovations.md`](docs/innovations.md):

1. **Private List Vault** — your personal blocklist, AES-256 encrypted inside this public repo; only CI with your secret can read it.
2. **LeakShield ID** — Indonesian-context threats (judol/pinjol patterns, `.id` threat domains) extracted from upstream threat lists.
3. **Provenance Lookup** — every full-tier domain mapped to the sources that listed it (`scripts/lookup.py`).
4. **ReplayShield** — dedicated list against session-replay / behaviour-recording services.
5. **Policy Compiler** — one `policy.json` compiled into profiles: `anak`, `panic`, `gamer`, `hemat`, `kerja` (see `docs/profiles.md`).
6. **Canary Domains** — per-device leak-detector hostnames + test protocol (`docs/canary.md`).
7. **Anti-Fingerprint Profile Generator** — seed-unique resolver profile (upstreams, TTL window, padding) instead of factory defaults.
8. **Verifiable No-Log Attestation** — daily git-committed config hash + no-log checks (`docs/attestation.md`).

## New in v1.3.0

9. **LeakShield ID v2** — smishing & APK-scam patterns (fake parcel receipts, courier scams, fake bank apps, "undangan.apk") join the judol/pinjol vocabulary, under the same rule: upstream threat lists accuse first, keywords only select.
10. **CloakShield** — first-party-looking hostnames proven to cloak third-party trackers behind CNAME records (AdGuard cname-trackers dataset), precision-filtered against generated bulk.
11. **PixelShield** — email tracking-pixel/click hosts: functional tracking subdomains from the cloaked-mail dataset plus email-platform tracking subdomains; platform apexes stay open.
12. **Verified Lists** — `lists/SHA256SUMS.txt` covers every published list; the Android app refuses a download whose hash does not match.

## Safety rules the builder enforces

Most filter lists are written for browsers, not DNS. Blindly converting
them breaks real sites, so the builder (`scripts/build.py`, stdlib only)
only accepts **whole-domain** rules:

- `||domain^` and `||domain^$important` become block entries.
- Path rules (`||facebook.com^*/logging/`), `$third-party`, `$script`,
  `$domain=…`, and `$badfilter` rules are **skipped** — they are not
  whole-domain blocks.
- Global `@@||domain^` exception rules are subtracted, including
  subdomains.
- Your `allowlist.txt` always wins; your `custom.txt` is always included.
- Output is deduplicated and sorted; an offline selftest
  (`scripts/selftest.py`) guards every rule above.

## Files

| File | Format | Use it in |
| --- | --- | --- |
| `lists/blocklist.txt` | one domain per line | Pi-hole, RethinkDNS, personalDNSfilter |
| `lists/blocklist.adguard.txt` | `||domain^` | AdGuard Home, AdGuard DNS |
| `lists/hosts.txt` | `0.0.0.0 domain` | hosts-file based blockers |
| `lists/blocklist-full.txt` | one domain per line | Full Protection tier, plain format |
| `lists/blocklist-full.adguard.txt` | `||domain^` | Full Protection tier for AdGuard Home |
| `lists/hosts-full.txt` | `0.0.0.0 domain` | Full Protection tier, hosts format |
| `lists/stats.json` | JSON | build stats (count, sources, date) |
| `lists/blocklist-leakshield-id.txt` | one domain per line | LeakShield ID (Indonesian-context threats) |
| `lists/blocklist-replay.txt` | one domain per line | ReplayShield (session-replay services) |
| `lists/blocklist-cloakshield.txt` | one domain per line | CloakShield (CNAME-cloaked trackers) |
| `lists/blocklist-pixelshield.txt` | one domain per line | PixelShield (email tracking hosts) |
| `lists/SHA256SUMS.txt` | `sha256  filename` | integrity manifest for all lists (Verified Lists) |
| `lists/provenance.json.gz` | gzipped JSON | domain → sources index for `lookup.py` |
| `lists/profiles/*.txt` | one domain per line | compiled profiles: anak, panic, gamer, hemat, kerja |

Raw URLs (replace after fork — these point at this repo):

```
https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/blocklist.txt
https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/blocklist.adguard.txt
https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/hosts.txt
https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/blocklist-full.txt
https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/blocklist-full.adguard.txt
https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/hosts-full.txt
```

## Updates

A GitHub Actions workflow rebuilds the lists daily (03:17 UTC) and
commits only when something changed. Run it manually any time from the
Actions tab, or locally:

```bash
python3 scripts/selftest.py        # offline, 21 checks
python3 scripts/build.py           # fetches upstream lists, rebuilds lists/
python3 scripts/privacy_audit.py   # offline: safe-domain + tracker audit
python3 scripts/compile_profiles.py  # compiles policy.json into lists/profiles/
python3 scripts/attest.py          # writes the no-log attestation
```

## Privacy: no log, no IP lookup, minimal cache, no cookie

Those properties live in the resolver, not the list — see
[`docs/privacy.md`](docs/privacy.md) for exactly who provides what,
[`docs/nextdns-full-protection.md`](docs/nextdns-full-protection.md)
for the equivalent NextDNS dashboard checklist, and
[`examples/adguard-home-privacy.yaml`](examples/adguard-home-privacy.yaml)
for a ready AdGuard Home profile with query log OFF, statistics OFF,
ECS (client-IP forwarding) OFF, and a small short-TTL cache.

## Credits & license

Built from the AdGuard DNS filter, AdGuard Mobile Ads filter, and
AdGuard Tracking Protection filter by the AdGuard team; those lists keep
their own licenses. The builder, docs, and compilation in this repo are
MIT — see [`LICENSE`](LICENSE).
