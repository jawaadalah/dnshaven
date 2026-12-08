#!/usr/bin/env python3
"""Canary Domains — personal DNS leak detector kit.

  python3 scripts/canary.py <device-name>

Generates 5 unique canary hostnames for a device and stores them in
data/canary.json. The hostnames live under the reserved .invalid TLD,
so they can never resolve to a real service. Leak test protocol
(docs/canary.md): temporarily enable logs on the resolver you want to
check, try to resolve the canary names while your phone is set to a
DIFFERENT resolver, and if a canary name shows up in the checked
resolver's log — or resolves at all — your queries are leaking.
"""
import hashlib
import json
import secrets
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "data" / "canary.json"

def main():
    if len(sys.argv) != 2:
        print("usage: canary.py <device-name>")
        return 2
    device = sys.argv[1].strip().lower().replace(" ", "-")
    data = {}
    if STORE.exists():
        data = json.loads(STORE.read_text(encoding="utf-8"))
    if device in data:
        print(f"canary set for {device} already exists ({len(data[device]['hostnames'])} hostnames)")
        return 0
    salt = secrets.token_hex(8)
    hostnames = []
    for i in range(5):
        token = hashlib.sha256(f"{device}:{salt}:{i}".encode()).hexdigest()[:16]
        hostnames.append(f"c{i}-{token}.canary.dnshaven.invalid")
    data[device] = {"created_utc": datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC"),
                    "hostnames": hostnames}
    STORE.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    print(f"CANARY CREATED for {device}:")
    for h in hostnames:
        print(f"  {h}")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
