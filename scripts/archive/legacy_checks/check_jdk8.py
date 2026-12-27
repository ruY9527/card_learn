"""精确检测 JDK9+ 违规：区分 Collectors.toList() （合法）与 Stream.toList()（非法）。"""
import io
import os
import re

JAVA = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java"

# Stream.toList() = 前面不是 Collectors. 的 .toList()
STREAM_TOLIST = re.compile(r"(?<!Collectors)\.toList\(\)")
OPT_ISEMPTY = re.compile(r"Optional[^;\n]*\.isEmpty\(\)|\.isEmpty\(\)\s*\)\s*\{")
ISBLANK = re.compile(r"\.isBlank\(\)")
LIST_OF = re.compile(r"\b(?:List|Set|Map)\.of\(")
VAR_DECL = re.compile(r"^\s*var\s+\w+\s*=", re.M)
RECORD = re.compile(r"^\s*(?:public\s+)?record\s+\w+\s*\(", re.M)
SWITCH_EXPR = re.compile(r"case\s+[^:]+->")
STRIP = re.compile(r"\.strip\(\)|\.stripLeading\(\)|\.stripTrailing\(\)")
REPEAT = re.compile(r"\.repeat\(\s*\d")

CHECKS = [
    ("Stream.toList() [Java16+]", STREAM_TOLIST),
    ("String.isBlank() [Java11+]", ISBLANK),
    ("List/Set/Map.of() [Java9+]", LIST_OF),
    ("var decl [Java10+]", VAR_DECL),
    ("record [Java16+]", RECORD),
    ("switch expr [Java14+]", SWITCH_EXPR),
    ("String.strip() [Java11+]", STRIP),
    ("String.repeat() [Java11+]", REPEAT),
]


def main():
    grand = 0
    for dirpath, _d, names in os.walk(JAVA):
        for n in names:
            if not n.endswith(".java"):
                continue
            path = os.path.join(dirpath, n)
            with io.open(path, "rb") as f:
                raw = f.read()
            if raw.startswith(b"\xef\xbb\xbf"):
                raw = raw[3:]
            text = raw.decode("utf-8", "replace")
            rel = os.path.relpath(path, JAVA)
            hit = False
            for name, pat in CHECKS:
                for m in pat.finditer(text):
                    lineno = text.count("\n", 0, m.start()) + 1
                    line = text.split("\n")[lineno - 1].strip()
                    print("%s:%d [%s] %s" % (rel, lineno, name, line[:130]))
                    grand += 1
                    hit = True
            # Optional.isEmpty 单独看：只报 java.util.Optional 变量上的 isEmpty
            for m in re.finditer(r"\.isEmpty\(\)", text):
                lineno = text.count("\n", 0, m.start()) + 1
                line = text.split("\n")[lineno - 1].strip()
                if "Optional" in line or re.search(r"opt\w*\.isEmpty\(\)", line):
                    print("%s:%d [Optional.isEmpty() Java11+] %s" % (rel, lineno, line[:130]))
                    grand += 1
                    hit = True
    print("TOTAL JDK9+ VIOLATIONS:", grand)


if __name__ == "__main__":
    main()
