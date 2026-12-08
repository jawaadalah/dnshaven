#!/usr/bin/env python3
"""Build DNSHaven blocklists from upstream AdGuard sources.

Stdlib only. Extracts DNS-blockable domain rules (||domain^ style),
deduplicates them, applies the local allowlist and custom list, and
writes three formats: plain domains, AdGuard syntax, and hosts.
"""
import json
import re
import sys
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

def build_tier(source_map, allowlist, safe, custom):
    """Fetch + parse one tier. Returns (domains, per_source, removed)."""
    domains = set(custom)
    exceptions = set()
    per_source = {}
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
    before = len(domains)
    domains = {d for d in domains
               if not is_allowed(d, allowlist)
               and not is_allowed(d, exceptions)
               and not is_allowed(d, safe)}
    return domains, per_source, before - len(domains)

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
    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")

    std, std_src, std_removed = build_tier(SOURCES, allowlist, safe, custom)
    std_ordered = sorted(std)
    write_tier(std_ordered, (
        f"# DNSHaven blocklist (standard tier)\n# Built: {now}\n"
        f"# Domains: {len(std_ordered)}\n"
        f"# Sources: AdGuard DNS filter, AdGuard Mobile Ads filter, "
        f"AdGuard Tracking Protection filter\n"
        f"# License: MIT (list compilation); upstream lists keep their own licenses\n"))

    full_map = dict(SOURCES)
    full_map.update(FULL_SOURCES)
    full, full_src, full_removed = build_tier(full_map, allowlist, safe, custom)
    full_ordered = sorted(full)
    write_tier(full_ordered, (
        f"# DNSHaven blocklist (FULL PROTECTION tier)\n# Built: {now}\n"
        f"# Domains: {len(full_ordered)}\n"
        f"# Sources: the standard tier plus HaGeZi Multi PRO, HaGeZi native "
        f"device tracker lists, fake, popupads, urlshortener and TIF mini\n"
        f"# License: MIT (list compilation); upstream lists keep their own licenses\n"),
        suffix="-full")

    stats = {"built_utc": now,
             "standard": {"total_domains": len(std_ordered),
                          "per_source_domains": std_src,
                          "removed_allowlist_exception_safe": std_removed},
             "full": {"total_domains": len(full_ordered),
                      "per_source_domains": full_src,
                      "removed_allowlist_exception_safe": full_removed},
             "custom_domains": len(custom),
             "safe_domains_enforced": len(safe)}
    (ROOT / "lists" / "stats.json").write_text(json.dumps(stats, indent=2) + "\n", encoding="utf-8")
    print(f"ALL DONE standard={len(std_ordered)} full={len(full_ordered)} "
          f"removed_std={std_removed} removed_full={full_removed}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
