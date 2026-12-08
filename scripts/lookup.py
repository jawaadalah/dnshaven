#!/usr/bin/env python3
"""Provenance lookup: why is this domain in DNSHaven, and who listed it?

  python3 scripts/lookup.py doubleclick.net
Reads lists/provenance.json.gz (built daily). Walks parent domains, so
a subdomain answer explains which blocked parent covers it.
"""
import gzip
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

def main():
    if len(sys.argv) != 2:
        print("usage: lookup.py <domain>")
        return 2
    query = sys.argv[1].strip().lower().strip(".")
    with gzip.open(ROOT / "lists" / "provenance.json.gz", "rt", encoding="utf-8") as fh:
        provenance = json.load(fh)
    parts = query.split(".")
    for i in range(len(parts) - 1):
        candidate = ".".join(parts[i:])
        if candidate in provenance:
            print(f"{query} is covered by blocked domain {candidate}")
            print(f"sources: {', '.join(provenance[candidate])}")
            return 0
    print(f"{query}: not in the DNSHaven full tier")
    return 1

if __name__ == "__main__":
    raise SystemExit(main())
