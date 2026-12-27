# -*- coding: utf-8 -*-
import io, os, re

BASE = r"D:\coding\github_self\card_learn\card-mini"
target = os.path.join(BASE, "pages", "progress-cards", "progress-cards.js")

raw = open(target, "rb").read()
if raw.startswith(b"\xef\xbb\xbf"):
    raw = raw[3:]
text = raw.decode("utf-8")
lines = text.split("\n")
for i in range(14, 24):
    print(f"[{i+1}] {lines[i]!r}")
print("-" * 40)
print("has replacement char:", "\ufffd" in text)
print("pua chars:", [hex(ord(c)) for c in text if 0xE000 <= ord(c) <= 0xF8FF][:10])
