# DNSHaven no-log attestation

Generated: 2026-12-08 10:17 UTC by `scripts/attest.py`.

Config file: `examples/adguard-home-privacy.yaml`
SHA-256: `9e68a37b1d77709b696666146bf46621e348ee90edad234eacd554cd17a74c48`

| Check | Result |
| --- | --- |
| Query log disabled | PASS |
| Statistics disabled | PASS |
| ECS / client-IP forwarding disabled | PASS |
| DNSSEC enabled | PASS |

Scope, honestly: this attests the config file above — its hash is
committed to git, so any later edit changes the hash and shows in
history. It proves the file disables logging; what a running server
does additionally depends on running this exact config, which is
why the file and this attestation live in the same repository.
