# Privacy settings — what "no log, no IP lookup, no cache, no cookie" really means

A blocklist is only a list of domains. The privacy properties below live
in the **resolver** that uses the list, so this page states plainly who
provides what:

| Promise | Provided by | How |
| --- | --- | --- |
| No log | Your resolver | AdGuard Home: use `examples/adguard-home-privacy.yaml` (query log + statistics OFF). NextDNS: Settings → Logs → turn OFF logs and set retention to zero, or pick a no-log storage region. |
| No IP lookup (no ECS) | Your resolver | AdGuard Home: `edns_client_subnet.enabled: false` (in the example file). This stops your IP/subnet being forwarded to upstream resolvers. |
| No / minimal cache | Your resolver | Fully disabling the cache is possible but slows every lookup and costs phone battery. The shipped example uses a small 4 MB cache with 30–300 s TTLs as the balance. Set `cache_size: 0` if you insist on no cache at all. |
| No cookie | DNS itself | DNS queries never carry cookies. Cookies only exist in web dashboards (NextDNS/AdGuard Home admin pages), never in the DNS traffic this list is used for. |
| No third-party list host | This repo | The lists are files in your own GitHub repository. Anyone fetching them talks to GitHub's CDN; the repository owner receives **no** visitor IP logs from GitHub. |

## Honest limits

- If you use NextDNS (or any hosted resolver) as the engine, its no-log
  promise is that provider's policy — the list being yours does not change
  who runs the engine. For a fully self-owned setup, run AdGuard Home
  yourself with the example profile above and this repo's list URL.
- NextDNS cannot import an external list URL; on NextDNS the same three
  AdGuard lists can simply be enabled as built-in blocklists. Use this
  repo's raw URLs in AdGuard Home, Pi-hole, RethinkDNS, or
  personalDNSfilter, which do accept list URLs.
