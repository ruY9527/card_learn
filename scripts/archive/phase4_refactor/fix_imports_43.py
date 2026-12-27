"""补齐 Task 4.3 改写后缺失的 VO import（处理 CRLF 行尾）。"""
import io
import os

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn\module"

NEEDED = {
    r"system\controller\SysOperLogController.java": [
        "com.card.learn.module.system.model.vo.SysOperLogVO",
    ],
    r"system\controller\SysRoleController.java": [
        "com.card.learn.module.system.model.vo.SysRoleVO",
    ],
    r"system\controller\SysConfigController.java": [
        "com.card.learn.module.system.model.vo.SysConfigVO",
    ],
    r"community\controller\AdminFeedbackController.java": [
        "com.card.learn.module.community.model.vo.BizFeedbackVO",
    ],
    r"community\controller\MiniFeedbackController.java": [
        "com.card.learn.module.community.model.vo.BizFeedbackVO",
    ],
}


def read(path):
    with io.open(path, "rb") as f:
        raw = f.read()
    if raw.startswith(b"\xef\xbb\xbf"):
        raw = raw[3:]
    return raw.decode("utf-8")


def write(path, text):
    with io.open(path, "wb") as f:
        f.write(text.encode("utf-8"))


def main():
    for rel, fqcns in NEEDED.items():
        path = os.path.join(BASE, rel)
        text = read(path)
        lines = text.split("\n")
        existing = set()
        last_import_idx = -1
        for i, line in enumerate(lines):
            s = line.strip()
            if s.startswith("import "):
                existing.add(s[7:].rstrip(";").strip())
                last_import_idx = i
        added = []
        for fqcn in fqcns:
            if fqcn in existing:
                continue
            added.append("import " + fqcn + ";")
        if not added:
            print("SKIP", rel)
            continue
        for offset, line in enumerate(added):
            lines.insert(last_import_idx + 1 + offset, line)
        write(path, "\n".join(lines))
        print("OK", rel, "added", len(added))


if __name__ == "__main__":
    main()
