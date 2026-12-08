# Private List Vault

Your personal blocklist says a lot about you — the services you use,
the topics you avoid. Hosted resolvers store that list in plaintext on
their servers. DNSHaven's vault keeps yours **encrypted inside this
public repository**:

1. Write your private domains in `vault/private.txt` (git-ignored, one
   domain per line). Never commit this file.
2. Encrypt it:
   `DNSHAVEN_VAULT_PASSPHRASE='your-passphrase' python3 scripts/vault.py encrypt vault/private.txt`
   → produces `vault/private.txt.enc` (AES-256-CBC + PBKDF2 via openssl).
   Commit only the `.enc` file.
3. Add the passphrase as a GitHub Actions **secret** named
   `DNSHAVEN_VAULT_PASSPHRASE` (repo Settings → Secrets → Actions).
4. Every build now decrypts the vault in memory, merges your domains,
   and records only the *count* in `lists/stats.json`
   (`vault_status` / `vault_domains`) — never the domains in any log
   or report beyond the final lists themselves.

Without the secret, builds skip the vault and say so
(`vault: vault-present-passphrase-not-set`). Losing the passphrase
means losing the vault contents — keep it in your password manager.
