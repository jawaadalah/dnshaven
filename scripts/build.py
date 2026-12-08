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

def main():
    allowlist = read_list_file(ROOT / "allowlist.txt")
    custom = read_list_file(ROOT / "custom.txt")
    domains = set(custom)
    exceptions = set()
    per_source = {}
    for name, url in SOURCES.items():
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
               if not is_allowed(d, allowlist) and not is_allowed(d, exceptions)}
    removed = before - len(domains)
    ordered = sorted(domains)

    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    header_plain = (
        f"# DNSHaven blocklist\n# Built: {now}\n# Domains: {len(ordered)}\n"
        f"# Sources: AdGuard DNS filter, AdGuard Mobile Ads filter, "
        f"AdGuard Tracking Protection filter\n# License: MIT (list compilation); "
        f"upstream lists keep their own licenses\n"
    )
    (ROOT / "lists" / "blocklist.txt").write_text(
        header_plain + "\n".join(ordered) + "\n", encoding="utf-8")
    (ROOT / "lists" / "blocklist.adguard.txt").write_text(
        header_plain.replace("#", "!") + "\n".join(f"||{d}^" for d in ordered) + "\n",
        encoding="utf-8")
    (ROOT / "lists" / "hosts.txt").write_text(
        header_plain + "\n".join(f"0.0.0.0 {d}" for d in ordered) + "\n",
        encoding="utf-8")
    stats = {"built_utc": now, "total_domains": len(ordered),
             "per_source_domains": per_source, "allowlist_and_exceptions_removed": removed,
             "custom_domains": len(custom)}
    (ROOT / "lists" / "stats.json").write_text(json.dumps(stats, indent=2) + "\n", encoding="utf-8")
    print(f"ALL DONE total={len(ordered)} per_source={per_source} removed_allowlist_or_exception={removed}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
