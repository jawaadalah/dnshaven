#!/usr/bin/env python3
"""Verifiable No-Log Attestation.

  python3 scripts/attest.py [config.yaml]

Hashes a resolver config and checks the no-log switches inside it,
then writes docs/attestation.md. Honest scope: this attests that the
CONFIG FILE disables logging/statistics/ECS and records its hash so
any later change is visible in git history. It cannot prove what a
running server process does — pair it with running this exact config.
"""
import hashlib
import re
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

CHECKS = [
    ("Query log disabled", r"querylog:\s*\n\s*enabled:\s*false"),
    ("Statistics disabled", r"statistics:\s*\n\s*enabled:\s*false"),
    ("ECS / client-IP forwarding disabled", r"edns_client_subnet:\s*\n\s*enabled:\s*false"),
    ("DNSSEC enabled", r"enable_dnssec:\s*true"),
]

def main():
    cfg = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "examples" / "adguard-home-privacy.yaml"
    text = cfg.read_text(encoding="utf-8")
    digest = hashlib.sha256(text.encode()).hexdigest()
    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    rows, all_pass = [], True
    for name, pattern in CHECKS:
        ok = re.search(pattern, text) is not None
        all_pass = all_pass and ok
        rows.append(f"| {name} | {'PASS' if ok else 'FAIL'} |")
    doc = "\n".join([
        "# DNSHaven no-log attestation", "",
        f"Generated: {now} by `scripts/attest.py`.", "",
        f"Config file: `{cfg.relative_to(ROOT) if cfg.is_relative_to(ROOT) else cfg}`",
        f"SHA-256: `{digest}`", "",
        "| Check | Result |", "| --- | --- |", *rows, "",
        "Scope, honestly: this attests the config file above — its hash is",
        "committed to git, so any later edit changes the hash and shows in",
        "history. It proves the file disables logging; what a running server",
        "does additionally depends on running this exact config, which is",
        "why the file and this attestation live in the same repository.", ""])
    (ROOT / "docs" / "attestation.md").write_text(doc, encoding="utf-8")
    print(f"ATTEST {'PASS' if all_pass else 'FAIL'} sha256={digest[:16]}... config={cfg.name}")
    return 0 if all_pass else 1

if __name__ == "__main__":
    raise SystemExit(main())
