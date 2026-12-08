#!/usr/bin/env python3
"""Offline selftest for the DNSHaven builder parsing rules. No network."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from build import extract_domains, extract_exceptions, is_allowed

sample = """
! a comment
[Adblock Plus 2.0]
||ads.example.com^
||tracker.example.net^$important
||sub.ads.example.org^
@@||white.example.com^
||white.example.com^
||example.com/path/banner.js
||wild*.example.com^
||UPPER.example.COM^
not-a-rule.example.com
||singlelabel^
||good.example.com^$badfilter
||facebook.example.com^*/logging/
||third.example.com^$third-party
||imp.example.com^$important
@@||sitenly.example.com^$domain=other.example
@@||global.example.com^
||global.example.com^
||*.xyz^
||tld^
"""
found = extract_domains(sample)
assert "ads.example.com" in found, found
assert "tracker.example.net" in found, found
assert "sub.ads.example.org" in found, found
assert "upper.example.com" in found, found
assert "imp.example.com" in found, found
assert "facebook.example.com" not in found, "path rule must not become a domain block"
assert "third.example.com" not in found, "$third-party rule must not become a DNS block"
assert "good.example.com" not in found, "$badfilter rule is disabled and must be skipped"
exc = extract_exceptions(sample)
assert "global.example.com" in exc, exc
assert "sitenly.example.com" not in exc, "$domain= exception is site-specific, not global"
assert "white.example.com" in exc, exc
assert "white.example.com" in found and "white.example.com" in exc, "builder subtracts exceptions in main()"
assert not any("/" in d or "*" in d for d in found), found
assert "singlelabel" not in found, found
assert is_allowed("cdn.good.com", {"good.com"})
assert is_allowed("good.com", {"good.com"})
assert not is_allowed("notgood.com", {"good.com"})
assert not is_allowed("good.com.evil.net", {"good.com"})
assert not any(d.endswith(".xyz") for d in found), "wildcard TLD rule must be skipped"
assert "tld" not in found
# Vault roundtrip (openssl, temp dir, test passphrase only)
import os, subprocess, tempfile
from pathlib import Path
with tempfile.TemporaryDirectory() as td:
    plain = Path(td) / "private.txt"
    plain.write_text("vault-test.example.com\n", encoding="utf-8")
    env = dict(os.environ, DNSHAVEN_VAULT_PASSPHRASE="selftest-only-passphrase")
    vault_py = Path(__file__).resolve().parent / "vault.py"
    r1 = subprocess.run([sys.executable, str(vault_py), "encrypt", str(plain)],
                        capture_output=True, text=True, env=env)
    assert r1.returncode == 0 and Path(str(plain) + ".enc").exists(), r1.stderr
    blob = Path(str(plain) + ".enc").read_bytes()
    assert b"vault-test" not in blob, "ciphertext must not contain the domain"
    plain.unlink()
    r2 = subprocess.run([sys.executable, str(vault_py), "decrypt", str(plain) + ".enc"],
                        capture_output=True, text=True, env=env)
    assert r2.returncode == 0 and "vault-test.example.com" in plain.read_text(), r2.stderr
print("SELFTEST PASS 21/21")
