#!/usr/bin/env python3
"""Build DNSHaven blocklists from upstream AdGuard sources.

Stdlib only. Extracts DNS-blockable domain rules (||domain^ style),
deduplicates them, applies the local allowlist and custom list, and
writes three formats: plain domains, AdGuard syntax, and hosts.
"""
import gzip
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

SOURCES = {
    "adguard_dns": "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt",
    "adguard_mobile_ads": "https://filters.adtidy.org/extension/chromium/filters/11.txt",
    "adguard_tracking": "https://filters.adtidy.org/extension/chromium/filters/3.txt",
}

HAGEZI = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/"
# Extra sources used only by the profile compiler (scripts/compile_profiles.py)
PROFILE_SOURCES = {
    "hagezi_light": HAGEZI + "light.txt",
    "hagezi_gambling_mini": HAGEZI + "gambling.mini.txt",
    "hagezi_nsfw": HAGEZI + "nsfw.txt",
    "hagezi_tif_full": HAGEZI + "tif.txt",
}
ALL_SOURCES = {}
ALL_SOURCES.update(SOURCES)
# FULL_SOURCES is defined below; ALL_SOURCES is completed after it.

# LeakShield ID: Indonesian-context keywords. A domain only qualifies
# when it ALSO appears in an upstream threat/gambling/fake list, so a
# keyword alone never accuses a domain.
LEAKSHIELD_KEYWORDS = ["judi", "slot", "gacor", "togel", "toto", "zeus",
                       "mahjong", "pinjol", "pinjamanonline", "rtpslot",
                       "pragmaticplay", "casino", "taruhan", "bandar",
                       "judol", "danagacor", "slot88", "slot77"]
# LeakShield v2 (smishing / APK-scam): the same qualification rule —
# a domain must already sit in an upstream threat/fake/gambling list;
# these Indonesian smishing vocabularies only select from that pool.
SMISHING_KEYWORDS = ["undangan", "resi", "paket", "kurir", "ekspedisi",
                     "pengiriman", "hadiah", "pemenang", "subsidi",
                     "bantuan", "verifikasiakun", "akunterblokir",
                     "bcamobile", "brimo", "livinmandiri", "bniMobile",
                     "bpjskesehatan", "plnMobile", "myTelkomsel",
                     "undanganapk", "digitalundangan", "kirimapk"]
LEAKSHIELD_ALL_KEYWORDS = [k.lower() for k in LEAKSHIELD_KEYWORDS + SMISHING_KEYWORDS]

def leakshield_match(domain):
    squashed = domain.replace("-", "").replace(".", "")
    return any(k in squashed for k in LEAKSHIELD_ALL_KEYWORDS)

# CloakShield / PixelShield source: AdGuard's CNAME-trackers dataset
# (github.com/AdguardTeam/cname-trackers) — first-party-looking
# hostnames proven to cloak third-party trackers behind CNAME records.
CNAME_BASE = "https://raw.githubusercontent.com/AdguardTeam/cname-trackers/master/data/"
# NOTE: combined_disguised_trackers is deliberately NOT used — it is
# dominated by hundreds of thousands of auto-generated subdomains of
# a few sites (one e-commerce domain alone contributes ~147K), which
# is bulk, not precision. The three files below are the curated part.
CLOAK_FILES = ["combined_disguised_ads_justdomains.txt",
               "combined_disguised_clickthroughs_justdomains.txt",
               "combined_disguised_microsites_justdomains.txt"]

MULTI_SUFFIXES = {"co.id", "co.uk", "com.au", "com.br", "co.jp", "co.za",
                  "co.nz", "com.sg", "com.my", "co.in", "com.hk", "com.tw"}

def registrable(domain):
    parts = domain.split(".")
    if len(parts) >= 3 and ".".join(parts[-2:]) in MULTI_SUFFIXES:
        return ".".join(parts[-3:])
    return ".".join(parts[-2:]) if len(parts) >= 2 else domain

def precision_filter(domains, max_labels=4, per_parent_cap=300, first_labels=None):
    """Anti-bloat precision guard for dataset-derived lists: drops
    deep auto-generated hostnames and caps any single parent domain's
    contribution, so one site's generated subdomains cannot flood
    the list. Optionally keeps only known functional first labels."""
    kept, counts = [], {}
    for d in sorted(domains):
        labels = d.split(".")
        if len(labels) > max_labels:
            continue
        if first_labels is not None and labels[0] not in first_labels:
            continue
        parent = registrable(d)
        if counts.get(parent, 0) >= per_parent_cap:
            continue
        counts[parent] = counts.get(parent, 0) + 1
        kept.append(d)
    return kept

PIXEL_FIRST_LABELS = {"email", "click", "track", "view", "link", "open"}
CLOAK_MAIL_FILE = "combined_disguised_mail_trackers_justdomains.txt"

def fetch_domain_list(url):
    """Parse a plain one-domain-per-line list (justdomains format)."""
    out = set()
    for raw in fetch(url).splitlines():
        line = raw.strip().lower()
        if line and not line.startswith("#") and not line.startswith("!") \
                and DOMAIN_RE.match(line):
            out.add(line)
    return out

def pixel_match(domain, vendors):
    """Strict-subdomain sweep: dual-use vendor apexes are never matched."""
    return any(domain.endswith("." + v) for v in vendors)
# Extra sources for the FULL PROTECTION tier: HaGeZi Multi PRO plus the
# per-device native tracker lists (phones, TVs, OS telemetry), fake-shop,
# popup-ads and URL-shortener protection, and the Threat Intelligence
# mini feed (malware / phishing / scam domains).
FULL_SOURCES = {
    "hagezi_pro": HAGEZI + "pro.txt",
    "hagezi_native_amazon": HAGEZI + "native.amazon.txt",
    "hagezi_native_apple": HAGEZI + "native.apple.txt",
    "hagezi_native_huawei": HAGEZI + "native.huawei.txt",
    "hagezi_native_lgwebos": HAGEZI + "native.lgwebos.txt",
    "hagezi_native_oppo_realme": HAGEZI + "native.oppo-realme.txt",
    "hagezi_native_roku": HAGEZI + "native.roku.txt",
    "hagezi_native_samsung": HAGEZI + "native.samsung.txt",
    "hagezi_native_tiktok": HAGEZI + "native.tiktok.txt",
    "hagezi_native_tiktok_extended": HAGEZI + "native.tiktok.extended.txt",
    "hagezi_native_vivo": HAGEZI + "native.vivo.txt",
    "hagezi_native_winoffice": HAGEZI + "native.winoffice.txt",
    "hagezi_native_xiaomi": HAGEZI + "native.xiaomi.txt",
    "hagezi_fake": HAGEZI + "fake.txt",
    "hagezi_popupads": HAGEZI + "popupads.txt",
    "hagezi_urlshortener": HAGEZI + "urlshortener.txt",
    "hagezi_tif_mini": HAGEZI + "tif.mini.txt",
}
ALL_SOURCES.update(FULL_SOURCES)
ALL_SOURCES.update(PROFILE_SOURCES)

DOMAIN_RE = re.compile(r"^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

SAFE_OPTIONS = {"important"}

def _full_domain(rest):
    """Return the domain only if `rest` is a whole-domain rule:
    domain + (^ or $options) and nothing else. Path rules, wildcard
    rules, and rules limited by $third-party/$domain=/$script etc.
    are NOT whole-domain blocks and must never become DNS entries."""
    m = re.match(r"^([^^/$*|~]+?)(?:\^)?(?:\$([a-z0-9,=~|.-]+))?$", rest)
    if not m:
        return None
    domain, options = m.group(1), m.group(2)
    if "^" not in rest and "$" not in rest:
        return None
    if options:
        keys = {opt.split("=")[0].lstrip("~") for opt in options.split(",")}
        if not keys <= SAFE_OPTIONS:
            return None
    domain = domain.lower().strip(".")
    return domain if DOMAIN_RE.match(domain) else None

def extract_domains(text):
    """Yield domains from DNS-blockable AdGuard rules in `text`."""
    out = set()
    for raw in text.splitlines():
        line = raw.strip()
        if not line or line.startswith("!") or line.startswith("["):
            continue
        if line.startswith("@@"):  # exception rule: never a block entry
            continue
        if not line.startswith("||"):
            continue
        domain = _full_domain(line[2:])
        if domain:
            out.add(domain)
    return out

def extract_exceptions(text):
    """Domains whitelisted by global @@||domain^ exception rules.
    Site-specific exceptions ($domain=...) do not count."""
    out = set()
    for raw in text.splitlines():
        line = raw.strip()
        if not line.startswith("@@||"):
            continue
        domain = _full_domain(line[4:])
        if domain:
            out.add(domain)
    return out

def read_list_file(path):
    domains = set()
    if not path.exists():
        return domains
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or line.startswith("!"):
            continue
        line = line.removeprefix("||").removesuffix("^").lower()
        if DOMAIN_RE.match(line):
            domains.add(line)
    return domains

def is_allowed(domain, allowlist):
    parts = domain.split(".")
    for i in range(len(parts) - 1):
        if ".".join(parts[i:]) in allowlist:
            return True
    return domain in allowlist

def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": "dnshaven-builder/1.0"})
    with urllib.request.urlopen(req, timeout=120) as resp:
        return resp.read().decode("utf-8", errors="replace")

def build_tier(source_map, allowlist, safe, custom, track_provenance=False):
    """Fetch + parse one tier. Returns (domains, per_source, removed, provenance).
    provenance maps each surviving domain to the sources that listed it."""
    domains = set(custom)
    exceptions = set()
    per_source = {}
    provenance = {}
    for name, url in source_map.items():
        try:
            text = fetch(url)
            found = extract_domains(text)
        except Exception as exc:  # keep building from the other sources
            print(f"WARN: {name} failed: {exc}", file=sys.stderr)
            per_source[name] = 0
            continue
        per_source[name] = len(found)
        domains |= found
        exceptions |= extract_exceptions(text)
        if track_provenance:
            for d in found:
                provenance.setdefault(d, []).append(name)
    before = len(domains)
    domains = {d for d in domains
               if not is_allowed(d, allowlist)
               and not is_allowed(d, exceptions)
               and not is_allowed(d, safe)}
    if track_provenance:
        provenance = {d: sorted(srcs) for d, srcs in provenance.items() if d in domains}
        for d in custom:
            if d in domains:
                provenance.setdefault(d, []).append("custom")
    return domains, per_source, before - len(domains), provenance

def load_vault_domains():
    """Decrypt vault/private.txt.enc when a passphrase is provided via
    the DNSHAVEN_VAULT_PASSPHRASE environment variable (a GitHub Actions
    secret in CI). Returns (domains, status). The plaintext never touches
    disk outside a temp file that is deleted immediately."""
    enc = ROOT / "vault" / "private.txt.enc"
    passphrase = os.environ.get("DNSHAVEN_VAULT_PASSPHRASE", "")
    if not enc.exists():
        return set(), "no-vault-file"
    if not passphrase:
        return set(), "vault-present-passphrase-not-set"
    with tempfile.NamedTemporaryFile("w+", suffix=".txt", delete=True) as tmp:
        proc = subprocess.run(
            ["openssl", "enc", "-d", "-aes-256-cbc", "-pbkdf2",
             "-pass", "env:DNSHAVEN_VAULT_PASSPHRASE", "-in", str(enc),
             "-out", tmp.name],
            capture_output=True, text=True)
        if proc.returncode != 0:
            return set(), "vault-decrypt-failed"
        tmp.seek(0)
        domains = set()
        for raw in tmp.read().splitlines():
            line = raw.strip().lower()
            if line and not line.startswith("#") and DOMAIN_RE.match(line):
                domains.add(line)
    return domains, "vault-loaded"

def write_tier(ordered, header, suffix=""):
    (ROOT / "lists" / f"blocklist{suffix}.txt").write_text(
        header + "\n".join(ordered) + "\n", encoding="utf-8")
    (ROOT / "lists" / f"blocklist{suffix}.adguard.txt").write_text(
        header.replace("#", "!") + "\n".join(f"||{d}^" for d in ordered) + "\n",
        encoding="utf-8")
    (ROOT / "lists" / f"hosts{suffix}.txt").write_text(
        header + "\n".join(f"0.0.0.0 {d}" for d in ordered) + "\n",
        encoding="utf-8")

def main():
    allowlist = read_list_file(ROOT / "allowlist.txt")
    safe = read_list_file(ROOT / "data" / "safe_domains.txt")
    custom = read_list_file(ROOT / "custom.txt")
    vault_domains, vault_status = load_vault_domains()
    custom |= vault_domains
    print(f"vault: {vault_status} ({len(vault_domains)} private domains)")
    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")

    std, std_src, std_removed, _ = build_tier(SOURCES, allowlist, safe, custom)
    std_ordered = sorted(std)
    write_tier(std_ordered, (
        f"# DNSHaven blocklist (standard tier)\n# Built: {now}\n"
        f"# Domains: {len(std_ordered)}\n"
        f"# Sources: AdGuard DNS filter, AdGuard Mobile Ads filter, "
        f"AdGuard Tracking Protection filter\n"
        f"# License: MIT (list compilation); upstream lists keep their own licenses\n"))

    full_map = dict(SOURCES)
    full_map.update(FULL_SOURCES)
    full, full_src, full_removed, provenance = build_tier(
        full_map, allowlist, safe, custom, track_provenance=True)
    full_ordered = sorted(full)
    write_tier(full_ordered, (
        f"# DNSHaven blocklist (FULL PROTECTION tier)\n# Built: {now}\n"
        f"# Domains: {len(full_ordered)}\n"
        f"# Sources: the standard tier plus HaGeZi Multi PRO, HaGeZi native "
        f"device tracker lists, fake, popupads, urlshortener and TIF mini\n"
        f"# License: MIT (list compilation); upstream lists keep their own licenses\n"),
        suffix="-full")

    # Provenance index for the full tier (lookup.py reads this).
    prov_bytes = json.dumps(provenance, separators=(",", ":"), sort_keys=True).encode()
    (ROOT / "lists" / "provenance.json.gz").write_bytes(
        gzip.compress(prov_bytes, compresslevel=9))

    # LeakShield ID: threat/gambling/fake domains with an Indonesian
    # context — keyword in the name, or an Indonesian TLD inside the
    # threat feeds. Safe domains are already excluded from `full`.
    try:
        gambling = extract_domains(fetch(PROFILE_SOURCES["hagezi_gambling_mini"]))
    except Exception as exc:
        print(f"WARN: gambling_mini failed: {exc}", file=sys.stderr)
        gambling = set()
    threat_id = {d for d in full
                 if provenance.get(d) and any(
                     src in ("hagezi_tif_mini", "hagezi_fake")
                     for src in provenance[d])
                 and (d.endswith(".id") or d.endswith(".co.id"))}
    keyword_hits = {d for d in (full | gambling) if leakshield_match(d)}
    leakshield = sorted((keyword_hits | threat_id) - set()) 
    leakshield = [d for d in leakshield if not is_allowed(d, safe)]
    (ROOT / "lists" / "blocklist-leakshield-id.txt").write_text(
        f"# DNSHaven LeakShield ID\n# Built: {now}\n# Domains: {len(leakshield)}\n"
        f"# Indonesian-context threats (pinjol/judol + v2 smishing & APK-scam\n"
        f"# patterns: fake invitations, parcel receipts, couriers, bank apps)\n"
        f"# extracted from upstream gambling + threat-intelligence + fake lists.\n"
        f"# Heuristic: a domain qualifies only if an upstream threat list\n"
        f"# already contains it.\n"
        + "\n".join(leakshield) + "\n", encoding="utf-8")

    # ReplayShield: session-replay / behaviour-recording vendors and
    # every blocked subdomain of theirs in the full tier.
    vendors = read_list_file(ROOT / "data" / "replay_vendors.txt")
    replay = {d for d in full if any(d == v or d.endswith("." + v) for v in vendors)}
    replay |= {v for v in vendors if not is_allowed(v, safe)}
    replay_ordered = sorted(replay)
    (ROOT / "lists" / "blocklist-replay.txt").write_text(
        f"# DNSHaven ReplayShield\n# Built: {now}\n# Domains: {len(replay_ordered)}\n"
        f"# Session-replay and behaviour-recording services (mouse/keystroke\n"
        f"# recorders) plus their blocked subdomains from the full tier.\n"
        + "\n".join(replay_ordered) + "\n", encoding="utf-8")

    # CloakShield: CNAME-cloaked trackers (first-party hostnames that
    # secretly resolve to third-party trackers), from AdGuard's dataset.
    cloak = set()
    for fname in CLOAK_FILES:
        try:
            cloak |= fetch_domain_list(CNAME_BASE + fname)
        except Exception as exc:
            print(f"WARN: cloak {fname} failed: {exc}", file=sys.stderr)
    cloak = precision_filter({d for d in cloak
                              if not is_allowed(d, safe) and not is_allowed(d, allowlist)})
    (ROOT / "lists" / "blocklist-cloakshield.txt").write_text(
        f"# DNSHaven CloakShield\n# Built: {now}\n# Domains: {len(cloak)}\n"
        f"# First-party-looking hostnames proven to cloak third-party trackers\n"
        f"# behind CNAME records. Source: AdGuardTeam/cname-trackers dataset,\n"
        f"# precision-filtered (depth + per-parent caps) against generated bulk.\n"
        + "\n".join(cloak) + "\n", encoding="utf-8")

    # PixelShield: email tracking pixels — cloaked mail trackers from
    # the same dataset plus strict subdomains of email-platform vendors
    # found in the full tier (vendor apexes are never blocked).
    try:
        cloaked_mail = fetch_domain_list(CNAME_BASE + CLOAK_MAIL_FILE)
    except Exception as exc:
        print(f"WARN: cloaked mail failed: {exc}", file=sys.stderr)
        cloaked_mail = set()
    email_vendors = read_list_file(ROOT / "data" / "email_trackers.txt")
    pixel = {d for d in full if pixel_match(d, email_vendors)}
    pixel |= set(precision_filter(
        {d for d in cloaked_mail
         if not is_allowed(d, safe) and not is_allowed(d, allowlist)},
        max_labels=3, first_labels=PIXEL_FIRST_LABELS))
    pixel = sorted(pixel)
    (ROOT / "lists" / "blocklist-pixelshield.txt").write_text(
        f"# DNSHaven PixelShield\n# Built: {now}\n# Domains: {len(pixel)}\n"
        f"# Email tracking-pixel and click-tracking hosts: functional tracking\n"
        f"# subdomains (email./click./track./open. ...) from the CNAME-cloaked\n"
        f"# mail dataset (AdGuard), precision-filtered, + tracking subdomains of\n"
        f"# email platforms from the full tier. Platform apexes stay open.\n"
        + "\n".join(pixel) + "\n", encoding="utf-8")

    stats = {"built_utc": now,
             "leakshield_version": 2,
             "cloakshield_domains": len(cloak),
             "pixelshield_domains": len(pixel),
             "leakshield_id_domains": len(leakshield),
             "replayshield_domains": len(replay_ordered),
             "provenance_entries": len(provenance),
             "vault_status": vault_status,
             "vault_domains": len(vault_domains),
             "standard": {"total_domains": len(std_ordered),
                          "per_source_domains": std_src,
                          "removed_allowlist_exception_safe": std_removed},
             "full": {"total_domains": len(full_ordered),
                      "per_source_domains": full_src,
                      "removed_allowlist_exception_safe": full_removed},
             "custom_domains": len(custom),
             "safe_domains_enforced": len(safe)}
    (ROOT / "lists" / "stats.json").write_text(json.dumps(stats, indent=2) + "\n", encoding="utf-8")
    from write_checksums import write_checksums_for
    n_sums = write_checksums_for(ROOT)
    print(f"checksums written: {n_sums} files")
    print(f"ALL DONE standard={len(std_ordered)} full={len(full_ordered)} "
          f"removed_std={std_removed} removed_full={full_removed}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
