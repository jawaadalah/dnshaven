#!/usr/bin/env python3
"""Policy Compiler — turn policy.json into ready-to-use profile lists.

  python3 scripts/compile_profiles.py
Each profile is a named source selection compiled with the same
whole-domain safety rules, safe-list enforcement and exception
subtraction as the main tiers. Outputs lists/profiles/<name>.txt and
docs/profiles.md.
"""
import json
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
from build import ALL_SOURCES, build_tier, read_list_file

def main():
    policy = json.loads((ROOT / "policy.json").read_text(encoding="utf-8"))
    allowlist = read_list_file(ROOT / "allowlist.txt")
    safe = read_list_file(ROOT / "data" / "safe_domains.txt")
    custom = read_list_file(ROOT / "custom.txt")
    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    outdir = ROOT / "lists" / "profiles"
    outdir.mkdir(parents=True, exist_ok=True)
    rows = []
    for name, cfg in policy["profiles"].items():
        source_map = {k: ALL_SOURCES[k] for k in cfg["sources"] if k in ALL_SOURCES}
        domains, per_source, removed, _ = build_tier(source_map, allowlist, safe, custom)
        ordered = sorted(domains)
        (outdir / f"{name}.txt").write_text(
            f"# DNSHaven profile: {name}\n# {cfg['description']}\n"
            f"# Built: {now}\n# Domains: {len(ordered)}\n"
            + "\n".join(ordered) + "\n", encoding="utf-8")
        rows.append((name, cfg["description"], len(ordered)))
        print(f"PROFILE {name}: {len(ordered)} domains (removed {removed})")
    doc = ["# DNSHaven compiled profiles", "",
           f"Generated: {now} by `scripts/compile_profiles.py` from `policy.json`.", "",
           "| Profile | Use | Domains |", "| --- | --- | --- |"]
    doc += [f"| [{n}](../lists/profiles/{n}.txt) | {d} | {c} |" for n, d, c in rows]
    doc += ["", "Raw URL pattern: "
            "`https://raw.githubusercontent.com/jawaadalah/dnshaven/main/lists/profiles/<name>.txt`", ""]
    (ROOT / "docs" / "profiles.md").write_text("\n".join(doc), encoding="utf-8")
    print(f"PROFILES DONE {len(rows)}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
