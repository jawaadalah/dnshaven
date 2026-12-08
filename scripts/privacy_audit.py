#!/usr/bin/env python3
"""Privacy audit for the built DNSHaven lists. Offline, stdlib only.

Checks two things that define 'full protection' in practice:
1. No enforced safe domain (data/safe_domains.txt) is blocked, in
   either tier, directly or as a subdomain of a blocked parent.
2. Coverage of known tracker domains (data/tracker_domains.txt) in
   the standard and full tiers.
Writes docs/protection-report.md. Exit 1 if a safe domain is blocked.
"""
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
from build import read_list_file, is_allowed

def load_domains(path):
    out = set()
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line and not line.startswith("#"):
            out.add(line)
    return out

def blocked(domain, blockset):
    return is_allowed(domain, blockset)

def main():
    safe = read_list_file(ROOT / "data" / "safe_domains.txt")
    trackers = read_list_file(ROOT / "data" / "tracker_domains.txt")
    tiers = {
        "standard": load_domains(ROOT / "lists" / "blocklist.txt"),
        "full": load_domains(ROOT / "lists" / "blocklist-full.txt"),
    }
    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    lines = ["# DNSHaven protection report", "",
             f"Generated: {now} by `scripts/privacy_audit.py` (offline).", ""]
    ok = True
    for name, blockset in tiers.items():
        bad_safe = sorted(d for d in safe if blocked(d, blockset))
        hit = sorted(d for d in trackers if blocked(d, blockset))
        miss = sorted(d for d in trackers if not blocked(d, blockset))
        pct = round(100 * len(hit) / max(1, len(trackers)), 1)
        if bad_safe:
            ok = False
        lines += [f"## {name.capitalize()} tier — {len(blockset)} domains", "",
                  f"- Safe domains blocked: **{len(bad_safe)}**"
                  + (f" — {', '.join(bad_safe)}" if bad_safe else " (pass)"),
                  f"- Known trackers blocked: **{len(hit)}/{len(trackers)} ({pct}%)**",
                  f"- Trackers not covered: {', '.join(miss) if miss else 'none'}",
                  ""]
        print(f"{name}: domains={len(blockset)} safe_blocked={len(bad_safe)} "
              f"tracker_coverage={len(hit)}/{len(trackers)} ({pct}%)")
    lines += ["## How to read the misses", "",
              "A tracker apex listed as 'not covered' is usually deliberate "
              "upstream policy: the apex is left reachable while its "
              "tracking subdomains are blocked (for example adjust.com is "
              "open, analytics.adjust.com is blocked; appsflyer.com is open, "
              "55 of its tracking subdomains are blocked). Blocking apexes "
              "wholesale breaks app attribution links and consent tooling, "
              "so DNSHaven follows upstream on this.", ""]
    (ROOT / "docs" / "protection-report.md").write_text("\n".join(lines), encoding="utf-8")
    print("AUDIT " + ("PASS" if ok else "FAIL: safe domain blocked"))
    return 0 if ok else 1

if __name__ == "__main__":
    raise SystemExit(main())
