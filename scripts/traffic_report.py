#!/usr/bin/env python3
"""
Traffic and funnel report from the nginx access logs on the EC2 host.

Runs ON the server (it needs sudo to read /var/log/nginx); use scripts/traffic-report.sh
to run it from a workstation. Reads logs only: no database access, no LLM or other paid
call, nothing is written, and no IP address is printed (counts only).

Why this exists (2026-12-27): raw log counts were ~85% bots, so "visitors" were meaningless.
A REAL VISITOR here is an IP that (a) has a normal browser user agent, not a known bot or
tool, and (b) fetched at least one CSS/JS/image asset - real browsers do, scrapers and
scanners almost never do. The site owner is excluded automatically: any IP that got a 200
from an /admin page in the window is treated as the owner.

Usage (on the server):  python3 traffic_report.py [--days 7]
"""
import argparse
import collections as C
import datetime as dt
import re
import subprocess
import sys
from urllib.parse import parse_qs, urlparse

LOG_RX = re.compile(
    r'^(\S+) \S+ \S+ \[([^\]]+)\] "(\S+) (\S+) [^"]*" (\d{3}) \S+ "([^"]*)" "([^"]*)"')
BOT_RX = re.compile(
    r'bot|crawl|spider|slurp|curl|python|go-http|scrapy|headless|wget|java/|okhttp|axios|'
    r'node-fetch|libwww|monitor|uptime|ahrefs|semrush|facebookexternalhit|preview|lighthouse|'
    r'zgrab|censys|expanse|nuclei|masscan|gpt|claude|perplexity|ccbot|bytespider|amazon|apple|'
    r'petal|yandex|baidu|duckduck|google|bing|\bk6\b|postman', re.I)
ASSET_RX = re.compile(r'\.(css|js|woff2?|png|jpe?g|gif|svg|ico|webp)$', re.I)
# Paths only scanners and crawlers request; any IP touching one is not a real visitor.
SCANNER_RX = re.compile(
    r'^/(robots\.txt|sitemap.*\.xml|\.env|\.git|config\.json|mcp|sse|api/mcp|boaform|actuator|'
    r'swagger|wp-|xmlrpc|\.aws|\.well-known/(?!security))|\.php$|\.map$', re.I)
GATED_RX = re.compile(r'^/(dashboard|research|watchlist|profile|enterprise|newsletter)(/|$)')
OWN_HOST = 'bigskylabs.ai'


def normalize(path):
    """Collapse slug-style paths so pages group together."""
    for prefix, label in (('/wiki/', '/wiki/{slug}'), ('/directory/', '/directory/{slug}'),
                          ('/legislation/', '/legislation/{id}'), ('/trends/', '/trends/{date}'),
                          ('/insights/', '/insights/{page}')):
        if path.startswith(prefix):
            return label
    return path


def read_log_lines(days):
    cmd = ("sudo sh -c 'zcat -f $(ls -1t /var/log/nginx/access.log* 2>/dev/null | head -%d)'"
           % (days + 2))
    out = subprocess.run(cmd, shell=True, capture_output=True, text=True, errors='ignore')
    return out.stdout.splitlines()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--days', type=int, default=7)
    args = ap.parse_args()
    cutoff = dt.datetime.utcnow() - dt.timedelta(days=args.days)

    rows = []
    for line in read_log_lines(args.days):
        m = LOG_RX.match(line)
        if not m:
            continue
        ip, ts, method, target, code, ref, ua = m.groups()
        try:
            when = dt.datetime.strptime(ts[:20], '%d/%b/%Y:%H:%M:%S')
        except ValueError:
            continue
        if when < cutoff:
            continue
        rows.append((ip, when, method, target, int(code), ref, ua))

    if not rows:
        print('No log lines in the window.')
        return

    owner = {r[0] for r in rows if r[3].startswith('/admin') and r[4] == 200}
    scanners = {r[0] for r in rows if SCANNER_RX.search(r[3].split('?')[0])}
    browser_ips, asset_ips = set(), set()
    for ip, when, method, target, code, ref, ua in rows:
        if ip in owner or ip in scanners or BOT_RX.search(ua) or ua in ('-', ''):
            continue
        browser_ips.add(ip)
        if ASSET_RX.search(target.split('?')[0]):
            asset_ips.add(ip)
    real = asset_ips  # browser UA AND fetched assets

    pages = C.defaultdict(set)      # page -> real IPs
    daily = C.defaultdict(set)      # date -> real IPs
    referrers, utm = C.Counter(), C.Counter()
    gated_ok = C.defaultdict(set)   # gated page -> real IPs with a 200
    not_found = C.Counter()
    funnel = C.defaultdict(set)
    posts = C.Counter()             # (path, status) for ALL clients, bots included
    errors = C.Counter()            # 5xx for ALL non-owner clients
    errors_by_day = C.Counter()
    no_ref_real = set()

    for ip, when, method, target, code, ref, ua in rows:
        path, _, query = target.partition('?')
        if ip in owner:
            continue
        if method == 'POST' and re.match(r'^/(register|login|forgot-password|api/v1/stripe)', path):
            posts[(path, code)] += 1
        if code >= 500:
            errors[(method, path, code)] += 1
            errors_by_day[when.date().isoformat()] += 1
        if ip not in real:
            continue
        daily[when.date().isoformat()].add(ip)
        if method == 'GET' and not ASSET_RX.search(path) and code < 400:
            pages[normalize(path)].add(ip)
            if GATED_RX.match(path) and code == 200:
                gated_ok[path].add(ip)
            if path in ('/pricing', '/register', '/tour', '/verify'):
                funnel[path].add(ip)
            if query:
                q = parse_qs(query)
                for key in ('utm_source', 'utm_medium', 'utm_campaign'):
                    if key in q:
                        utm[f'{key}={q[key][0]}'] += 1
        if method == 'GET' and code == 404 and not ASSET_RX.search(path):
            not_found[normalize(path)] += 1
        host = urlparse(ref).netloc.lower() if ref not in ('-', '') else ''
        if host and OWN_HOST not in host and not re.match(r'^[\d.:]+$', host):
            referrers[host] += 1
        elif not host:
            no_ref_real.add(ip)

    print(f'=== Traffic report: last {args.days} days (UTC) ===')
    print(f'Log requests: {len(rows):,}   owner IPs excluded: {len(owner)}   '
          f'scanner/crawler IPs excluded: {len(scanners - owner)}')
    print(f'Browser-UA visitors: {len(browser_ips - owner):,}   '
          f'REAL visitors (browser + loaded assets): {len(real - owner):,}\n')

    print('Real visitors per day:')
    for day in sorted(daily):
        print(f'  {day}  {len(daily[day])}')

    print('\nTop pages by real visitors:')
    for page, ips in sorted(pages.items(), key=lambda kv: -len(kv[1]))[:20]:
        print(f'  {page:36} {len(ips):4}')

    print('\nFunnel (real visitors):')
    for step in ('/tour', '/pricing', '/register', '/verify'):
        print(f'  GET {step:12} {len(funnel[step]):4}')
    reg = {c: n for (p, c), n in posts.items() if p == '/register'}
    print(f'  POST /register by status (all clients incl. bots): {dict(sorted(reg.items()))}')
    print('    302 = account created, 200 = form re-shown (validation failed), 5xx = server error')
    stripe = {f'{p.rsplit("/", 1)[-1]}:{c}': n for (p, c), n in posts.items() if 'stripe' in p}
    print(f'  Stripe POSTs: {stripe or "none"}')

    print('\nReferrers (real visitors; none = typed/bookmark/stripped):')
    for host, n in referrers.most_common(10):
        print(f'  {host:36} {n:4}')
    print(f'  (no referrer)                        {len(no_ref_real):4} visitors')
    print('  UTM tags seen:', dict(utm.most_common(10)) or 'none - add ?utm_source=... to shared links')

    print('\nGated-page 200s by real non-owner visitors:')
    if gated_ok:
        for page, ips in sorted(gated_ok.items(), key=lambda kv: -len(kv[1]))[:12]:
            print(f'  {page:36} {len(ips):4}')
    else:
        print('  none')

    print('\n5xx server errors (all non-owner clients):')
    if errors:
        print('  per day:', dict(sorted(errors_by_day.items())),
              '(502 bursts usually = a restart/deploy)')
        for (method, path, code), n in errors.most_common(10):
            print(f'  {code} {method:4} {path:34} {n:4}')
    else:
        print('  none')

    print('\nTop 404s hit by real visitors:')
    for page, n in not_found.most_common(8):
        print(f'  {page:36} {n:4}')


if __name__ == '__main__':
    sys.exit(main())
