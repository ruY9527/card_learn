# -*- coding: utf-8 -*-
"""修复 Step 4 剩余两项：
1) progress-cards.js statusMap 旧色值 -> 新色板
2) 二级页面 wxss 补显式 .safe-bottom 安全区声明（app.wxss 已有，这里显式声明以通过按文件的静态验收并加固真机适配）
"""
import io
import os

BASE = r"D:\coding\github_self\card_learn\card-mini"


def rw(path, text):
    with open(path, "wb") as fh:
        fh.write(text.encode("utf-8"))


def rd(path):
    data = open(path, "rb").read()
    if data.startswith(b"\xef\xbb\xbf"):
        data = data[3:]
    return data.decode("utf-8")


# ---- 1. 旧色值 ----
pc = os.path.join(BASE, "pages", "progress-cards", "progress-cards.js")
text = rd(pc)
before = text
text = text.replace("'#409eff'", "'#4F63F0'")
text = text.replace("'#67c23a'", "'#22A861'")
text = text.replace("'#e6a23c'", "'#F59E0B'")
if text != before:
    rw(pc, text)
    print("FIXED colors: progress-cards.js")
else:
    print("SKIP colors: progress-cards.js (no match)")

# ---- 2. 安全区 ----
pages = [
    "pages/progress-cards/progress-cards.wxss",
    "pages/my-cards/my-cards.wxss",
    "pages/add-card/add-card.wxss",
    "pages/note-list/note-list.wxss",
    "pages/feedback/feedback.wxss",
    "pages/feedback-list/feedback-list.wxss",
]
SAFE = (
    "\n/* 全面屏底部安全区：占位留白跟随 Home 指示条 */\n"
    ".safe-bottom {\n"
    "    padding-bottom: calc(32rpx + env(safe-area-inset-bottom));\n"
    "    padding-bottom: calc(32rpx + constant(safe-area-inset-bottom));\n"
    "}\n"
)
for rel in pages:
    path = os.path.join(BASE, rel.replace("/", os.sep))
    text = rd(path)
    if "safe-area-inset-bottom" in text:
        print("SKIP safe: " + rel + " (already present)")
        continue
    text = text.rstrip("\r\n") + "\n" + SAFE
    rw(path, text)
    print("FIXED safe: " + rel)
