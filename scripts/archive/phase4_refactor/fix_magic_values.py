"""Task 4.4：把魔法值替换为枚举常量（幂等，只做精确字符串替换）。"""
import io
import os
import sys

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn"

AUDIT_IMPORT = "import com.card.learn.common.constant.CardAuditStatus;\n"
STUDY_IMPORT = "import com.card.learn.common.constant.StudyStatus;\n"
USER_IMPORT = "import com.card.learn.common.constant.UserStatus;\n"

# 每个文件: (相对路径, [(旧, 新)...], 需要补的 import 列表)
JOBS = [
    # ---- 审批状态 ----
    (
        r"module\content\service\impl\BizCardDraftServiceImpl.java",
        [
            ('if (!"0".equals(draft.getAuditStatus())) {',
             'if (!CardAuditStatus.isPending(draft.getAuditStatus())) {'),
            ('if ("1".equals(dto.getAuditStatus())) {',
             'if (CardAuditStatus.isApproved(dto.getAuditStatus())) {'),
            ('} else if ("2".equals(dto.getAuditStatus())) {',
             '} else if (CardAuditStatus.isRejected(dto.getAuditStatus())) {'),
        ],
        [AUDIT_IMPORT],
    ),
    (
        r"module\content\service\impl\BizCardServiceImpl.java",
        [
            ('if (!"0".equals(card.getAuditStatus())) {',
             'if (!CardAuditStatus.isPending(card.getAuditStatus())) {'),
        ],
        [AUDIT_IMPORT],
    ),
    # ---- 用户状态 ----
    (
        r"module\auth\service\impl\EmailAuthServiceImpl.java",
        [
            ('user.setStatus("0");', 'user.setStatus(UserStatus.ACTIVE.getCode());'),
        ],
        [USER_IMPORT],
    ),
    # ---- 学习状态（数值比较） ----
    (
        r"module\report\service\impl\LearningStatsServiceImpl.java",
        [
            ("if (record.getStatus() == 2) {", "if (StudyStatus.isMastered(record.getStatus())) {"),
            ("} else if (record.getStatus() == 1) {", "} else if (StudyStatus.isVague(record.getStatus())) {"),
        ],
        [STUDY_IMPORT],
    ),
    (
        r"module\learning\service\impl\BizUserProgressServiceImpl.java",
        [
            ("if (progress.getStatus() != null && progress.getStatus() > 0) {",
             "if (StudyStatus.isLearned(progress.getStatus())) {"),
        ],
        [],
    ),
    (
        r"module\learning\service\impl\MiniLearningServiceImpl.java",
        [
            ("if (dto.getStatus() != null && dto.getStatus() > 0) {",
             "if (StudyStatus.isLearned(dto.getStatus())) {"),
        ],
        [STUDY_IMPORT],
    ),
]


def read(path):
    with io.open(path, "rb") as f:
        raw = f.read()
    if raw.startswith(b"\xef\xbb\xbf"):
        raw = raw[3:]
    return raw.decode("utf-8")


def write(path, text):
    with io.open(path, "wb") as f:
        f.write(text.encode("utf-8"))


def ensure_import(text, imp):
    name = imp.strip()[7:-1]
    if ("import " + name + ";") in text:
        return text
    lines = text.split("\n")
    last = -1
    for i, line in enumerate(lines):
        if line.strip().startswith("import "):
            last = i
    if last < 0:
        return text
    lines.insert(last + 1, imp.strip())
    return "\n".join(lines)


def main():
    changed = 0
    for rel, pairs, imports in JOBS:
        path = os.path.join(BASE, rel)
        if not os.path.exists(path):
            print("MISSING", rel)
            continue
        text = read(path)
        original = text
        for old, new in pairs:
            if old in text:
                text = text.replace(old, new)
            else:
                print("  SNIPPET NOT FOUND", rel, "->", old[:80])
        for imp in imports:
            text = ensure_import(text, imp)
        if text != original:
            write(path, text)
            changed += 1
            print("OK", rel)
        else:
            print("NOCHANGE", rel)
    print("TOTAL CHANGED:", changed)


if __name__ == "__main__":
    sys.exit(main())
