#!/usr/bin/env python3
"""Private List Vault — encrypt your personal blocklist so it can live
in this public repo without anyone reading your choices.

Usage:
  DNSHAVEN_VAULT_PASSPHRASE='...' python3 scripts/vault.py encrypt vault/private.txt
  DNSHAVEN_VAULT_PASSPHRASE='...' python3 scripts/vault.py decrypt vault/private.txt.enc
Encryption: openssl AES-256-CBC with PBKDF2 (stdlib + openssl CLI only).
In CI, set the passphrase as the GitHub Actions secret
DNSHAVEN_VAULT_PASSPHRASE and scripts/build.py merges the decrypted
domains automatically; without the secret the vault is skipped.
"""
import os
import subprocess
import sys
from pathlib import Path

def run(mode, path):
    passphrase = os.environ.get("DNSHAVEN_VAULT_PASSPHRASE", "")
    if not passphrase:
        print("ERROR: set DNSHAVEN_VAULT_PASSPHRASE first", file=sys.stderr)
        return 2
    src = Path(path)
    if mode == "encrypt":
        dst = src.with_suffix(src.suffix + ".enc")
        args = ["openssl", "enc", "-aes-256-cbc", "-salt", "-pbkdf2",
                "-pass", "env:DNSHAVEN_VAULT_PASSPHRASE", "-in", str(src), "-out", str(dst)]
    else:
        dst = src.with_suffix("") if src.suffix == ".enc" else src.with_suffix(".txt")
        args = ["openssl", "enc", "-d", "-aes-256-cbc", "-pbkdf2",
                "-pass", "env:DNSHAVEN_VAULT_PASSPHRASE", "-in", str(src), "-out", str(dst)]
    proc = subprocess.run(args, capture_output=True, text=True)
    if proc.returncode != 0:
        print(f"ERROR: openssl failed: {proc.stderr.strip()}", file=sys.stderr)
        return 1
    print(f"VAULT {mode.upper()} OK -> {dst}")
    return 0

if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] not in ("encrypt", "decrypt"):
        print(__doc__)
        raise SystemExit(2)
    raise SystemExit(run(sys.argv[1], sys.argv[2]))
