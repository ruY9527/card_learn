#!/usr/bin/env python3
"""上线后轻量冒烟检查脚本（v3.4，纯标准库零依赖）"""

import argparse
import sys
import urllib.error
import urllib.request


def probe(url, expected_statuses, token=None):
    headers = {}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, method="GET", headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=8) as resp:
            code = resp.getcode()
    except urllib.error.HTTPError as e:
        code = e.code
    except Exception as e:
        print(f"FAIL  {url} -> {e}")
        return False
    ok = code in expected_statuses
    tag = "OK  " if ok else "FAIL"
    print(f"{tag}  {url} -> HTTP {code} (expected {sorted(expected_statuses)})")
    return ok


def main():
    parser = argparse.ArgumentParser(description="Card Learn post-deploy smoke checker")
    parser.add_argument("--base-url", default="http://127.0.0.1:8080", help="Backend base URL")
    parser.add_argument("--token", default=None, help="Optional JWT bearer token for authenticated probes")
    args = parser.parse_args()
    base = args.base_url.rstrip("/")

    checks = [
        (f"{base}/actuator/health", {200}),
        (f"{base}/miniprogram/majors", {200}),
        (f"{base}/learning/exam/papers", {401, 403}),
        (f"{base}/learning/roadmap/active", {401, 403}),
        (f"{base}/learning/sprint/risk-report", {401, 403}),
    ]
    all_ok = all(probe(url, statuses) for url, statuses in checks)

    if args.token:
        authed = [
            f"{base}/learning/briefing/today",
            f"{base}/learning/stats/weak-tags",
            f"{base}/learning/roadmap/active",
        ]
        all_ok = all(probe(url, {200}, token=args.token) for url in authed) and all_ok

    if not all_ok:
        sys.exit(1)
    print("RESULT: SMOKE CHECK PASSED")


if __name__ == "__main__":
    main()
