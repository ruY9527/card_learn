import io, os, re

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn\module"
TARGETS = [
    ("system", "SysConfig"), ("system", "SysRole"), ("system", "SysMenu"),
    ("system", "SysOperLog"), ("system", "SysRequestLog"),
    ("content", "BizCard"), ("content", "BizCardDraft"),
    ("content", "BizTag"), ("content", "BizMajor"),
    ("community", "BizFeedback"), ("learning", "BizUserProgress"),
]

def read(p):
    raw = open(p, "rb").read()
    if raw.startswith(b"\xef\xbb\xbf"):
        raw = raw[3:]
    return raw.decode("utf-8")

for dom, name in TARGETS:
    p = os.path.join(BASE, dom, "model", "entity", name + ".java")
    if not os.path.exists(p):
        print("MISSING", p)
        continue
    text = read(p)
    print("=" * 20, dom, name)
    lines = text.split("\n")
    for i, ln in enumerate(lines):
        s = ln.strip()
        if s.startswith("@TableName") or s.startswith("@TableId") or s.startswith("@TableLogic") or s.startswith("@TableField") or s.startswith("private ") or s.startswith("@JsonFormat"):
            print("%4d| %s" % (i + 1, s))
