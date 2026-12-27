"""Phase 4 收尾自检：JDK8 语法红线、运维文件完整性、BOM、旧包名残留。"""
import io
import os
import re
import subprocess

ROOT = r"D:\coding\github_self\card_learn"
BOOT = os.path.join(ROOT, "card-learn-boot")
JAVA = os.path.join(BOOT, "src", "main", "java")

JDK9_PATTERNS = {
    "String.isBlank()": re.compile(r"\.isBlank\(\)"),
    "List.of(": re.compile(r"\bList\.of\("),
    "Set.of(": re.compile(r"\bSet\.of\("),
    "Map.of(": re.compile(r"\bMap\.of\("),
    "var (local)": re.compile(r"^\s*var\s+\w+\s*=", re.M),
    "record decl": re.compile(r"^\s*(public\s+)?record\s+\w+\s*\(", re.M),
    "switch expression": re.compile(r"=>\s*[^;]+;", re.M),
    "Optional.isEmpty()": re.compile(r"\.isEmpty\(\)\s*\?|Optional[^;]*\.isEmpty\(\)"),
    "String.repeat(": re.compile(r"\.repeat\("),
    "Stream.toList()": re.compile(r"\.toList\(\)"),
}

OPS_FILES = [
    "conf/application.yml",
    "build.sh",
    "build-and-run.sh",
    "card-learn.sh",
]

OLD_PKG = re.compile(
    r"com\.card\.learn\.(controller|service\.impl|mapper|entity|dto|vo|config|filter|util)\."
)


def iter_files(base, exts):
    for dirpath, _d, names in os.walk(base):
        for n in names:
            if any(n.endswith(e) for e in exts):
                yield os.path.join(dirpath, n)


def read(path):
    with io.open(path, "rb") as f:
        raw = f.read()
    bom = raw.startswith(b"\xef\xbb\xbf")
    if bom:
        raw = raw[3:]
    return raw.decode("utf-8", "replace"), bom


def main():
    print("===== 1. JDK 8/17 compatibility scan =====")
    total = 0
    for path in iter_files(JAVA, [".java"]):
        text, _ = read(path)
        rel = os.path.relpath(path, BOOT)
        for name, pat in JDK9_PATTERNS.items():
            for m in pat.finditer(text):
                lineno = text.count("\n", 0, m.start()) + 1
                print("  [%s] %s:%d" % (name, rel, lineno))
                total += 1
    print("  JDK9+ violations:", total)

    print("===== 2. operational files intact =====")
    for rel in OPS_FILES:
        p = os.path.join(BOOT, rel.replace("/", os.sep))
        if os.path.exists(p):
            size = os.path.getsize(p)
            print("  OK %s (%d bytes)" % (rel, size))
        else:
            print("  MISSING %s" % rel)

    print("===== 3. BOM scan =====")
    bom_files = []
    for path in iter_files(BOOT, [".java", ".xml", ".yml"]):
        if os.path.basename(path).startswith("."):
            continue
        _t, bom = read(path)
        if bom:
            bom_files.append(os.path.relpath(path, BOOT))
    print("  BOM files:", len(bom_files), bom_files[:10])

    print("===== 4. old package residue =====")
    residue = 0
    for path in iter_files(BOOT, [".java", ".xml"]):
        if os.path.normpath(path).find(os.path.normpath(os.path.join("src", "test"))) >= 0:
            continue
        text, _ = read(path)
        for m in OLD_PKG.finditer(text):
            lineno = text.count("\n", 0, m.start()) + 1
            print("  %s:%d %s" % (os.path.relpath(path, BOOT), lineno, m.group(0)))
            residue += 1
    print("  old package residues:", residue)

    print("===== 5. XML namespace vs mapper class =====")
    xml_base = os.path.join(BOOT, "src", "main", "resources", "mapper")
    bad = []
    ns_re = re.compile(r'<mapper\s+namespace="([^"]+)"')
    for path in iter_files(xml_base, [".xml"]):
        text, _ = read(path)
        m = ns_re.search(text)
        if not m:
            bad.append((os.path.relpath(path, xml_base), "no namespace"))
            continue
        ns = m.group(1)
        cls_path = os.path.join(JAVA, ns.replace(".", os.sep) + ".java")
        if not os.path.exists(cls_path):
            bad.append((os.path.relpath(path, xml_base), ns))
    print("  bad namespaces:", len(bad), bad)

    print("===== 6. mapper-locations / type-aliases =====")
    for rel in ["src/main/resources/application.yml",
                "src/main/resources/application-docker.yml",
                "conf/application.yml"]:
        p = os.path.join(BOOT, rel.replace("/", os.sep))
        text, _ = read(p)
        for key in ["mapper-locations", "type-aliases-package"]:
            for line in text.split("\n"):
                if key in line:
                    print("  %s -> %s" % (rel, line.strip()))


if __name__ == "__main__":
    main()
