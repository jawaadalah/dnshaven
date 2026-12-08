# DNSHaven innovations (v1.2.0)

Features built for DNSHaven that the big list projects and hosted
resolvers do not ship as such. Each entry states its limits honestly.

1. **Private List Vault** (`scripts/vault.py`, `docs/vault.md`) —
   your personal blocklist, AES-256 encrypted inside a public repo;
   only CI with your secret can read it during builds.
2. **LeakShield ID** (`lists/blocklist-leakshield-id.txt`) —
   Indonesian-context threats (judol vocabulary: slot/gacor/togel/
   zeus/mahjong, pinjol patterns, plus `.id` domains inside threat
   feeds) extracted from upstream gambling/threat/fake lists.
   Heuristic by design: a domain qualifies only if an upstream threat
   list already contains it; the safe list still overrides.
3. **Provenance Lookup** (`scripts/lookup.py`,
   `lists/provenance.json.gz`) — every full-tier domain mapped to the
   sources that listed it, rebuilt daily. Ask any domain *why* it is
   blocked and *who* says so.
4. **ReplayShield** (`lists/blocklist-replay.txt`) — a dedicated list
   for session-replay and behaviour-recording services (mouse,
   scroll and form-input recorders) and their blocked subdomains,
   instead of burying them inside generic analytics.
5. **Policy Compiler** (`policy.json`, `scripts/compile_profiles.py`) —
   one policy file compiled into situation profiles: `anak` (family),
   `panic` (maximum, 1.1M+ domains), `gamer` (light/fast), `hemat`
   (battery saver), `kerja` (work/focus). See `docs/profiles.md`.
6. **Canary Domains** (`scripts/canary.py`, `docs/canary.md`) —
   unique per-device hostnames under `.invalid` plus a protocol to
   detect DNS leaks and resolver bypass on your own networks.
7. **Anti-Fingerprint Profile Generator**
   (`scripts/fingerprint_profile.py`) — a seed-derived resolver
   profile: shuffled DoH upstreams, unique cache TTL window, RFC 8467
   padding size, QNAME minimisation — so your resolver does not share
   the factory-default fingerprint. Sample:
   `examples/fingerprint-profile.sample.yaml`.
8. **Verifiable No-Log Attestation** (`scripts/attest.py`,
   `docs/attestation.md`) — daily, git-committed attestation: the
   resolver config's SHA-256 plus PASS/FAIL checks that its query
   log, statistics and ECS are disabled. It attests the config file —
   running that exact config is what makes it true, and any edit
   changes the hash in public history.
