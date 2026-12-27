#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Phase 3 包结构迁移脚本（幂等）。

映射表直接从 scripts/migrate-package.ps1 中解析，避免两处维护。
用法：
    python scripts/migrate_package.py base
    python scripts/migrate_package.py base,system,auth
    python scripts/migrate_package.py all            # 全部 9 组
    python scripts/migrate_package.py all --skip-xml
"""
import os
import re
import sys
import shutil

ROOT = r"D:\coding\github_self\card_learn"
BOOT = os.path.join(ROOT, "card-learn-boot")
JAVA_BASE = os.path.join(BOOT, "src", "main", "java", "com", "card", "learn")
TEST_BASE = os.path.join(BOOT, "src", "test", "java")
XML_BASE = os.path.join(BOOT, "src", "main", "resources", "mapper")
PS1 = os.path.join(ROOT, "scripts", "migrate-package.ps1")


def load_map():
    """从 PS1 解析 groupMap 与 xmlDomain。"""
    text = open(PS1, encoding="utf-8").read()
    group_map = {}
    current = None
    in_group = False
    for line in text.splitlines():
        m = re.match(r"""^\$groupMap\['(\w+)'\]\s*=\s*@\{""", line.strip())
        if m:
            current = m.group(1)
            group_map[current] = {}
            in_group = True
            continue
        if in_group:
            if line.strip() == "}":
                in_group = False
                current = None
                continue
            m2 = re.match(r"""^\s*'(\w+)'\s*=\s*'([\w.]+)'\s*$""", line)
            if m2:
                group_map[current][m2.group(1)] = m2.group(2)

    xml_domain = {}
    in_xml = False
    for line in text.splitlines():
        if line.strip().startswith("$xmlDomain = @{"):
            in_xml = True
            continue
        if in_xml:
            if line.strip() == "}":
                break
            for cls, dom in re.findall(r"""'(\w+)'\s*=\s*'(\w+)'""", line):
                xml_domain[cls] = dom
    return group_map, xml_domain


def read_text(path):
    raw = open(path, "rb").read()
    if raw.startswith(b"\xef\xbb\xbf"):
        raw = raw[3:]
    return raw.decode("utf-8")


def write_text(path, text):
    with open(path, "wb") as fh:
        fh.write(text.encode("utf-8"))


def walk_java(base):
    out = []
    if not os.path.isdir(base):
        return out
    for dirpath, _dirnames, filenames in os.walk(base):
        for fn in filenames:
            if fn.endswith(".java"):
                out.append(os.path.join(dirpath, fn))
    return out


def main():
    argv = [a for a in sys.argv[1:] if not a.startswith("--")]
    flags = [a for a in sys.argv[1:] if a.startswith("--")]
    skip_xml = "--skip-xml" in flags

    group_map, xml_domain = load_map()

    groups = []
    if not argv or argv[0] == "all":
        groups = list(group_map.keys())
    else:
        groups = [g.strip() for g in argv[0].split(",") if g.strip()]
    for g in groups:
        if g not in group_map:
            raise SystemExit("未知组: " + g)

    moving = {}
    for g in groups:
        moving.update(group_map[g])

    full_map = {}
    for g in group_map:
        full_map.update(group_map[g])

    # ---------- 1. 移动 java 文件 ----------
    moved = 0
    for cls, pkg in moving.items():
        rel = pkg.replace("com.card.learn.", "").replace(".", os.sep)
        target_dir = os.path.join(JAVA_BASE, rel)
        target = os.path.join(target_dir, cls + ".java")
        if os.path.exists(target):
            continue
        src = None
        for cand in walk_java(JAVA_BASE):
            if os.path.basename(cand) == cls + ".java":
                src = cand
                break
        if src is None:
            print("  [warn] 未找到源文件: " + cls + ".java")
            continue
        os.makedirs(target_dir, exist_ok=True)
        shutil.move(src, target)
        moved += 1

    # ---------- 2. 已迁移类索引 ----------
    migrated = {}
    for cls, pkg in full_map.items():
        rel = pkg.replace("com.card.learn.", "").replace(".", os.sep)
        if os.path.exists(os.path.join(JAVA_BASE, rel, cls + ".java")):
            migrated[cls] = pkg + "." + cls

    files = walk_java(JAVA_BASE) + walk_java(TEST_BASE)

    pkg_re = re.compile(r"(?m)^package\s+([\w.]+)\s*;")
    imp_re = re.compile(r"(?m)^import\s+(static\s+)?(com\.card\.learn\.[\w.]+)\.(\w+)\s*;")
    wild_re = re.compile(r"(?m)^import\s+com\.card\.learn\.([\w.]+)\.\*\s*;[ \t]*\r?\n")

    # ---------- 3. 重写 package + 既有 import ----------
    for path in files:
        text = read_text(path)
        orig = text
        cls = os.path.basename(path)[:-5]

        if cls in migrated:
            text = pkg_re.sub("package " + full_map[cls] + ";", text, count=1)

        # 通配符 import：仅当目标包目录已无 java 文件时移除
        def wild_repl(m):
            sub = m.group(1)
            sub_dir = os.path.join(JAVA_BASE, sub.replace(".", os.sep))
            remain = len([n for n in os.listdir(sub_dir) if n.endswith(".java")]) if os.path.isdir(sub_dir) else 0
            return "" if remain == 0 else m.group(0)

        text = wild_re.sub(wild_repl, text)

        def imp_repl(m):
            static_kw, _pkg, name = m.group(1) or "", m.group(2), m.group(3)
            if name in migrated:
                return "import " + static_kw + migrated[name] + ";"
            return m.group(0)

        text = imp_re.sub(imp_repl, text)

        # 去重：同一文件内完全相同的 import 行只保留第一次出现（Phase 2 脚本遗留）
        seen = set()
        dedup = []
        for ln in text.splitlines(True):
            key = ln.strip()
            if key.startswith("import "):
                if key in seen:
                    continue
                seen.add(key)
            dedup.append(ln)
        text = "".join(dedup)

        if text != orig:
            write_text(path, text)

    # ---------- 4. 按引用补全缺失 import ----------
    added = 0
    imp_any_re = re.compile(r"(?m)^import\s+(?:static\s+)?[\w.]+\s*;[ \t]*\r?\n?")
    for path in files:
        text = read_text(path)
        cls = os.path.basename(path)[:-5]

        m = pkg_re.search(text)
        own_pkg = m.group(1) if m else ""

        body = re.sub(r"(?m)^(package|import)\s+.*$", "", text)

        need = []
        for cand, fq in migrated.items():
            if cand == cls:
                continue
            if fq.rsplit(".", 1)[0] == own_pkg:
                continue
            if re.search(r"(?m)^import\s+(?:static\s+)?" + re.escape(fq) + r"\s*;", text):
                continue
            if re.search(r"\b" + re.escape(cand) + r"\b", body):
                need.append(fq)
        if not need:
            continue

        need = sorted(set(need))
        new_stmts = "".join("import " + fq + ";\n" for fq in need)

        last = None
        for last in imp_any_re.finditer(text):
            pass

        if last is not None:
            pos = last.end()
            text = text[:pos] + new_stmts + text[pos:]
        else:
            pm = pkg_re.search(text)
            if not pm:
                continue
            pos = text.find("\n", pm.end())
            if pos < 0:
                pos = pm.end()
            else:
                pos += 1
            text = text[:pos] + "\n" + new_stmts + text[pos:]

        write_text(path, text)
        added += len(need)

    # ---------- 5. XML 按域移动 ----------
    xml_moved = 0
    if not skip_xml and os.path.isdir(XML_BASE):
        for fn in sorted(os.listdir(XML_BASE)):
            if not fn.endswith(".xml"):
                continue
            full = os.path.join(XML_BASE, fn)
            if not os.path.isfile(full):
                continue
            cls = fn[:-4]
            dom = xml_domain.get(cls)
            if not dom:
                print("  [warn] XML 未定义域: " + fn)
                continue
            tdir = os.path.join(XML_BASE, dom)
            os.makedirs(tdir, exist_ok=True)
            shutil.move(full, os.path.join(tdir, fn))
            xml_moved += 1

    # ---------- 6. XML 全限定名改写 ----------
    if not skip_xml and os.path.isdir(XML_BASE):
        for dirpath, _d, filenames in os.walk(XML_BASE):
            for fn in filenames:
                if not fn.endswith(".xml"):
                    continue
                p = os.path.join(dirpath, fn)
                text = read_text(p)
                orig = text
                for cls, pkg in full_map.items():
                    text = re.sub(r"com\.card\.learn\.[\w.]*?\." + re.escape(cls) + r"\b",
                                  pkg + "." + cls, text)
                if text != orig:
                    write_text(p, text)

    print("groups      : " + ",".join(groups))
    print("java moved  : " + str(moved))
    print("imports add : " + str(added))
    print("xml moved   : " + str(xml_moved))
    print("indexed     : " + str(len(migrated)))


if __name__ == "__main__":
    main()
