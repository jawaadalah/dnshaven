# DNSHaven protection report

Generated: 2026-12-10 04:58 UTC by `scripts/privacy_audit.py` (offline).

## Standard tier — 202395 domains

- Safe domains blocked: **0** (pass)
- Known trackers blocked: **39/59 (66.1%)**
- Trackers not covered: adjust.com, ads.yahoo.com, amplitude.com, analytics.twitter.com, appsflyer.com, branch.io, bugsnag.com, googlesyndication.com, googletagmanager.com, heap.io, logrocket.com, matomo.cloud, mixpanel.com, newrelic.com, parsely.com, quantcast.com, rubiconproject.com, sentry.io, snowplowanalytics.com, yandex.ru

## Full tier — 457087 domains

- Safe domains blocked: **0** (pass)
- Known trackers blocked: **51/59 (86.4%)**
- Trackers not covered: adjust.com, analytics.twitter.com, appsflyer.com, googletagmanager.com, logrocket.com, quantcast.com, rubiconproject.com, yandex.ru

## How to read the misses

A tracker apex listed as 'not covered' is usually deliberate upstream policy: the apex is left reachable while its tracking subdomains are blocked (for example adjust.com is open, analytics.adjust.com is blocked; appsflyer.com is open, 55 of its tracking subdomains are blocked). Blocking apexes wholesale breaks app attribution links and consent tooling, so DNSHaven follows upstream on this.
