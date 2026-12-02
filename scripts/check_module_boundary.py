#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""检查跨模块注入 Mapper 违规：module.<domain>.* 中注入的 Mapper 必须属于同一 domain。"""
import os
import re
import sys

ROOT = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn"
MODULE = os.path.join(ROOT, "module")

# 1) Mapper 简单名 -> 所属 domain
mapper_domain = {}
for domain in os.listdir(MODULE):
    mdir = os.path.join(MODULE, domain, "mapper")
    if not os.path.isdir(mdir):
        continue
    for fn in os.listdir(mdir):
        if fn.endswith("Mapper.java"):
            mapper_domain[fn[:-5]] = domain

field_re = re.compile(r"private\s+final\s+(\w+Mapper)\s+\w+\s*;")
import_re = re.compile(r"^import\s+(?:static\s+)?com\.card\.learn\.module\.(\w+)\.[\w.]*?\.(\w+Mapper)\s*;", re.M)

violations = []
for domain in sorted(os.listdir(MODULE)):
    ddir = os.path.join(MODULE, domain)
    if not os.path.isdir(ddir):
        continue
    for dirpath, _dirnames, filenames in os.walk(ddir):
        for fn in filenames:
            if not fn.endswith(".java"):
                continue
            path = os.path.join(dirpath, fn)
            with open(path, "r", encoding="utf-8") as fh:
                text = fh.read()
            for m in field_re.finditer(text):
                cls = m.group(1)
                owner = mapper_domain.get(cls)
                if owner and owner != domain:
                    line = text[:m.start()].count("\n") + 1
                    violations.append(
                        "%s:%d injected %s (owner domain=%s, current domain=%s)"
                        % (os.path.relpath(path, ROOT), line, cls, owner, domain)
                    )

print("mapper classes indexed: %d" % len(mapper_domain))
if violations:
    print("CROSS-MODULE MAPPER INJECTION: %d" % len(violations))
    for v in violations:
        print("  " + v)
    sys.exit(1)
print("CROSS-MODULE MAPPER INJECTION: 0")
