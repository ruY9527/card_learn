"""Task 4.4 前置：扫描魔法值（状态字面量、状态数值比较）。"""
import io
import os
import re

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn"

PATTERNS = {
    "setStatus string literal": re.compile(r'setStatus\(\s*"[^"]*"\s*\)'),
    "auditStatus literal compare": re.compile(r'"\d"\s*\.equals\(\s*\w+\.getAuditStatus\(\)\s*\)|getAuditStatus\(\)\s*\.equals\(\s*"[^"]*"'),
    "status numeric compare": re.compile(r'getStatus\(\)\s*(==|!=|>=|<=|>|<)\s*\d'),
    "status int literal assign": re.compile(r'setStatus\(\s*\d\s*\)'),
    "delFlag literal compare": re.compile(r'getDelFlag\(\)\s*\.equals\(\s*"[^"]*"'),
}


def iter_java():
    for dirpath, _dirnames, filenames in os.walk(BASE):
        for name in filenames:
            if name.endswith(".java"):
                yield os.path.join(dirpath, name)


def main():
    hits = {k: [] for k in PATTERNS}
    for path in iter_java():
        with io.open(path, "rb") as f:
            raw = f.read()
        if raw.startswith(b"\xef\xbb\xbf"):
            raw = raw[3:]
        text = raw.decode("utf-8", "replace")
        rel = os.path.relpath(path, BASE)
        for lineno, line in enumerate(text.split("\n"), 1):
            for key, pat in PATTERNS.items():
                if pat.search(line):
                    hits[key].append((rel, lineno, line.strip()))
    for key in PATTERNS:
        print("=== %s : %d ===" % (key, len(hits[key])))
        for rel, lineno, line in hits[key]:
            print("  %s:%d: %s" % (rel, lineno, line[:150]))
    print("TOTAL:", sum(len(v) for v in hits.values()))


if __name__ == "__main__":
    main()
