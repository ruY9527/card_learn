# -*- coding: utf-8 -*-
"""card-mini UI 重构静态验收（计划第五章 5 项检查）。
用法: python scripts/verify_mini_ui.py
退出码 0 = 全部通过；1 = 有检查组失败。
"""
import io
import json
import os
import re
import sys

sys.stdout.reconfigure(encoding="utf-8")

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "card-mini")
ROOT = os.path.abspath(ROOT)

OLD_COLORS = re.compile(r"#409EFF|#667eea|#764ba2|#43e97b", re.I)
EMOJI = re.compile(
    "[\U0001F000-\U0001FAFF]"
    "|[\u2190-\u21FF]"
    "|[\u2300-\u23FF]"
    "|[\u25A0-\u25FF]"
    "|[\u2600-\u27BF]"
    "|[\u2B00-\u2BFF]"
    "|[\uFE0F\u20E3]"
)
HANDLER = re.compile(
    r'(?:bind|catch)(?:tap|longpress|longtap|input|change|confirm|focus|blur|submit|reset|'
    r'scroll|scrolltolower|scrolltoupper|touchstart|touchmove|touchend|touchcancel|load|error|'
    r'columnchange|linechange|play|pause|ended|timeupdate|waiting|progress|update|ready|'
    r'begindrag|tapdrag|drag|dragend)\s*=\s*"([^"{}]+)"'
)

REQUIRED_SAFE = [
    "custom-tab-bar/index.wxss",
    "pages/index/index.wxss",
    "pages/study/study.wxss",
    "pages/card/card.wxss",
    "pages/profile/profile.wxss",
    "pages/progress-cards/progress-cards.wxss",
    "pages/my-cards/my-cards.wxss",
    "pages/add-card/add-card.wxss",
    "pages/comment-list/comment-list.wxss",
    "pages/note-list/note-list.wxss",
    "pages/feedback/feedback.wxss",
    "pages/feedback-list/feedback-list.wxss",
]


def read(path):
    with open(path, "rb") as fh:
        data = fh.read()
    if data.startswith(b"\xef\xbb\xbf"):
        data = data[3:]
    return data.decode("utf-8", errors="replace")


def walk(exts):
    for dirpath, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [d for d in dirnames if d not in (".git", "node_modules", "miniprogram_npm")]
        for name in filenames:
            if os.path.splitext(name)[1].lower() in exts:
                yield os.path.join(dirpath, name)


def rel(path):
    return os.path.relpath(path, ROOT).replace("\\", "/")


failures = []


def report(label, hits):
    if hits:
        failures.append(label)
        print("  FAIL  %s: %d" % (label, len(hits)))
        for item in hits[:40]:
            print("          %s" % item)
    else:
        print("  OK    %s: 0" % label)


# 1. 旧色值残留
print("=== 1. 旧主色 / 旧紫蓝渐变残留 (#409EFF / #667eea / #764ba2 / #43e97b) ===")
hits = []
for path in walk({".wxss", ".wxml", ".json", ".js", ".wxs"}):
    for num, line in enumerate(read(path).splitlines(), 1):
        if OLD_COLORS.search(line):
            hits.append("%s:%d  %s" % (rel(path), num, line.strip()))
report("old color leftovers", hits)

# 2. 底部安全区适配
print("=== 2. 底部安全区适配覆盖 (safe-area-inset-bottom) ===")
safe_files = []
for path in walk({".wxss"}):
    if "safe-area-inset-bottom" in read(path):
        safe_files.append(rel(path))
print("  files with safe-area (%d): %s" % (len(safe_files), ", ".join(sorted(safe_files))))
missing = []
for item in REQUIRED_SAFE:
    path = os.path.join(ROOT, item)
    if not os.path.exists(path):
        missing.append("%s (file missing)" % item)
        continue
    if "safe-area-inset-bottom" not in read(path):
        missing.append(item)
report("missing safe-area coverage", missing)

# 3. WXML UI Emoji
print("=== 3. WXML 中 UI Emoji 残留 ===")
hits = []
for path in walk({".wxml"}):
    text = read(path)
    for num, line in enumerate(text.splitlines(), 1):
        found = EMOJI.findall(line)
        if found:
            codes = ", ".join("U+%04X" % ord(c) for c in found)
            hits.append("%s:%d  [%s]  %s" % (rel(path), num, codes, line.strip()))
report("UI emoji in wxml", hits)

# 4. 事件绑定存在性
print("=== 4. WXML 事件绑定在对应 JS 中是否存在 ===")
missing = []
for path in walk({".wxml"}):
    js = re.sub(r"\.wxml$", ".js", path)
    if not os.path.exists(js):
        continue
    js_text = read(js)
    wxml_text = read(path)
    for match in HANDLER.finditer(wxml_text):
        fn = match.group(1).strip()
        if not fn:
            continue
        simple = fn.split(".")[-1]
        probe = re.compile(r"(?:^|[\s,{;])" + re.escape(simple) + r"\s*(?:\(|:)", re.M)
        # 绑定名允许带 - 连字符，转成驼峰或原样匹配
        camel = re.sub(r"-([a-z])", lambda m: m.group(1).upper(), simple)
        if probe.search(js_text):
            continue
        probe2 = re.compile(r"(?:^|[\s,{;])" + re.escape(camel) + r"\s*(?:\(|:)", re.M)
        if probe2.search(js_text):
            continue
        missing.append("%s -> %s" % (rel(path), simple))
report("MISSING HANDLER", missing)

# 5. JSON 语法
print("=== 5. JSON 文件语法校验 ===")
hits = []
for path in walk({".json"}):
    try:
        json.loads(read(path))
    except Exception as exc:  # noqa: BLE001
        hits.append("%s -> %s" % (rel(path), exc))
report("INVALID JSON", hits)

print("")
if not failures:
    print("RESULT: ALL CHECKS PASSED")
    sys.exit(0)
print("RESULT: %d CHECK GROUP(S) FAILED -> %s" % (len(failures), ", ".join(failures)))
sys.exit(1)
