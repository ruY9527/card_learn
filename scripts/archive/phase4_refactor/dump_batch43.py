import io, os

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn"
OUT = r"D:\coding\github_self\card_learn\.tmp_head\batch43.txt"

FILES = [
    "module/system/model/vo/UserDetailVO.java",
    "module/system/service/ISysConfigService.java",
    "module/system/service/impl/SysConfigServiceImpl.java",
    "module/system/service/ISysRoleService.java",
    "module/system/service/impl/SysRoleServiceImpl.java",
    "module/system/service/ISysMenuService.java",
    "module/system/service/impl/SysMenuServiceImpl.java",
    "module/system/service/impl/AuthUserProviderImpl.java",
    "module/system/service/impl/SysUserServiceImpl.java",
    "module/system/service/ISysOperLogService.java",
    "module/system/service/impl/SysOperLogServiceImpl.java",
    "module/system/service/ISysRequestLogService.java",
    "module/system/service/impl/SysRequestLogServiceImpl.java",
    "module/system/controller/SysOperLogController.java",
    "module/content/service/IBizMajorService.java",
    "module/content/service/impl/BizMajorServiceImpl.java",
    "module/content/service/IBizTagService.java",
    "module/content/service/impl/BizTagServiceImpl.java",
    "module/content/controller/BizTagController.java",
    "module/content/controller/BizMajorController.java",
    "module/content/controller/BizCardController.java",
    "module/content/service/IBizCardTagService.java",
    "module/content/service/impl/BizCardTagServiceImpl.java",
    "module/community/service/IBizFeedbackService.java",
    "module/community/service/impl/BizFeedbackServiceImpl.java",
    "module/community/controller/AdminFeedbackController.java",
    "module/learning/service/IBizUserProgressService.java",
    "module/learning/service/impl/BizUserProgressServiceImpl.java",
    "module/learning/controller/BizUserProgressController.java",
    "module/learning/model/vo/ProgressStatsVO.java",
    "module/auth/service/impl/AuthServiceImpl.java",
]

buf = []
for rel in FILES:
    p = os.path.join(BASE, rel.replace("/", "\\"))
    buf.append("=" * 30 + " FILE: " + rel)
    if not os.path.exists(p):
        buf.append("!!! MISSING")
        continue
    raw = open(p, "rb").read()
    if raw.startswith(b"\xef\xbb\xbf"):
        raw = raw[3:]
    text = raw.decode("utf-8")
    for i, ln in enumerate(text.split("\n")):
        buf.append("%4d| %s" % (i + 1, ln))

out = "\n".join(buf)
with open(OUT, "wb") as f:
    f.write(out.encode("utf-8"))
print("wrote", OUT, len(out))
