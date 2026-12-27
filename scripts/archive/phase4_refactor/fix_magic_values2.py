"""Task 4.4 第二批：community 评论/回复/反馈状态魔法值 -> CommentStatus 枚举。"""
import io
import os
import sys

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn"
IMP = "import com.card.learn.common.constant.CommentStatus;"

JOBS = [
    (
        r"module\community\service\impl\BizCardCommentServiceImpl.java",
        [
            ('comment.setStatus("0");', "comment.setStatus(CommentStatus.PENDING.getCode());"),
            ('feedback.setStatus("0");', "feedback.setStatus(CommentStatus.PENDING.getCode());"),
            ('feedback.setStatus("1");', "feedback.setStatus(CommentStatus.PROCESSED.getCode());"),
            ('comment.setStatus("2");', "comment.setStatus(CommentStatus.DELETED.getCode());"),
        ],
    ),
    (
        r"module\community\service\impl\BizCardReplyServiceImpl.java",
        [
            ('reply.setStatus("0");', "reply.setStatus(CommentStatus.PENDING.getCode());"),
        ],
    ),
    (
        r"module\community\controller\MiniCommentController.java",
        [
            ('queryDTO.setStatus("0");', "queryDTO.setStatus(CommentStatus.PENDING.getCode());"),
        ],
    ),
    (
        r"module\community\controller\MiniFeedbackController.java",
        [
            ('feedback.setStatus("0");', "feedback.setStatus(CommentStatus.PENDING.getCode());"),
        ],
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
    name = imp[len("import "):-1]
    if ("import " + name + ";") in text:
        return text
    lines = text.split("\n")
    last = -1
    for i, line in enumerate(lines):
        if line.strip().startswith("import "):
            last = i
    if last < 0:
        return text
    lines.insert(last + 1, imp)
    return "\n".join(lines)


def main():
    changed = 0
    for rel, pairs in JOBS:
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
                print("  SNIPPET NOT FOUND", rel, "->", old)
        text = ensure_import(text, IMP)
        if text != original:
            write(path, text)
            changed += 1
            print("OK", rel)
        else:
            print("NOCHANGE", rel)
    print("TOTAL CHANGED:", changed)


if __name__ == "__main__":
    sys.exit(main())
