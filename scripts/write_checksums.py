#!/usr/bin/env python3
"""Write lists/SHA256SUMS.txt covering every published list file.
Consumers (e.g. the DNSHaven Android app) verify downloaded lists
against this manifest before loading them — a list whose hash does
not match is refused. Run last in the build chain."""
import hashlib
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

def write_checksums_for(root):
    lists = Path(root) / "lists"
    entries = []
    for f in sorted(lists.rglob("*")):
        if f.is_file() and f.name != "SHA256SUMS.txt":
            digest = hashlib.sha256(f.read_bytes()).hexdigest()
            entries.append(f"{digest}  {f.relative_to(lists).as_posix()}")
    out = lists / "SHA256SUMS.txt"
    out.write_text("\n".join(entries) + "\n", encoding="utf-8")
    return len(entries)

def main():
    n = write_checksums_for(ROOT)
    print(f"checksums: {n} files")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
