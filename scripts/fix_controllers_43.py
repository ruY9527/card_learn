"""Task 4.3 批量改写 Controller：把直接暴露 Entity 的返回类型换成等字段 VO。

只做精确的字符串替换（幂等），不改路由注解、不改 @ApiOperation 文案。
"""
import io
import os
import sys

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn\module"

# (相对路径, 旧 import 块, 新 import 块, [(旧片段, 新片段), ...])
JOBS = [
    # ---------------- community ----------------
    (
        r"community\controller\AdminFeedbackController.java",
        "import com.card.learn.module.community.model.entity.BizFeedback;\n",
        "import com.card.learn.module.community.model.vo.BizFeedbackVO;\n",
        [
            ("public Result<BizFeedback> getById(", "public Result<BizFeedbackVO> getById("),
            ("BizFeedback feedback = feedbackService.getById(id);",
             "BizFeedbackVO feedback = feedbackService.getFeedbackVOById(id);"),
            ("return Result.success(feedbackService.lambdaQuery().eq(BizFeedback::getStatus, \"0\").count());",
             "return Result.success(feedbackService.getPendingCount());"),
        ],
    ),
    (
        r"community\controller\MiniFeedbackController.java",
        "import com.card.learn.module.community.model.entity.BizFeedback;\n",
        "import com.card.learn.module.community.model.entity.BizFeedback;\n"
        "import com.card.learn.module.community.model.vo.BizFeedbackVO;\n",
        [
            ("public Result<Page<BizFeedback>> getUserFeedbackList(",
             "public Result<Page<BizFeedbackVO>> getUserFeedbackList("),
            ("return Result.success(feedbackService.pageUserFeedback(queryDTO));",
             "return Result.success(feedbackService.pageUserFeedbackVOs(queryDTO));"),
            ("public Result<BizFeedback> getFeedbackDetail(",
             "public Result<BizFeedbackVO> getFeedbackDetail("),
            ("BizFeedback feedback = feedbackService.getById(id);",
             "BizFeedbackVO feedback = feedbackService.getFeedbackVOById(id);"),
        ],
    ),
    # ---------------- system ----------------
    (
        r"system\controller\SysConfigController.java",
        "import com.card.learn.module.system.model.entity.SysConfig;\n",
        "import com.card.learn.module.system.model.entity.SysConfig;\n"
        "import com.card.learn.module.system.model.vo.SysConfigVO;\n",
        [
            ("public Result<List<SysConfig>> getAllConfigs(", "public Result<List<SysConfigVO>> getAllConfigs("),
            ("return Result.success(configService.getAllConfigs());",
             "return Result.success(configService.listConfigVOs());"),
            ("public Result<SysConfig> getConfigByKey(", "public Result<SysConfigVO> getConfigByKey("),
            ("SysConfig config = configService.getConfigByKey(key);",
             "SysConfigVO config = configService.getConfigVOByKey(key);"),
        ],
    ),
    (
        r"system\controller\SysRoleController.java",
        "import com.card.learn.module.system.model.entity.SysRole;\n",
        "import com.card.learn.module.system.model.entity.SysRole;\n"
        "import com.card.learn.module.system.model.vo.SysRoleVO;\n",
        [
            ("public Result<Page<SysRole>> page(", "public Result<Page<SysRoleVO>> page("),
            ("return Result.success(roleService.pageRoles(roleName, pageNum, pageSize));",
             "return Result.success(roleService.pageRoleVOs(roleName, pageNum, pageSize));"),
            ("public Result<List<SysRole>> list(", "public Result<List<SysRoleVO>> list("),
            ("return Result.success(roleService.list());", "return Result.success(roleService.listRoleVOs());"),
            ("public Result<SysRole> getById(", "public Result<SysRoleVO> getById("),
            ("return Result.success(roleService.getById(id));", "return Result.success(roleService.getRoleVOById(id));"),
        ],
    ),
    (
        r"system\controller\SysMenuController.java",
        "import com.card.learn.module.system.model.entity.SysMenu;\n",
        "import com.card.learn.module.system.model.entity.SysMenu;\n"
        "import com.card.learn.module.system.model.vo.SysMenuVO;\n",
        [
            ("public Result<List<SysMenu>> list(", "public Result<List<SysMenuVO>> list("),
            ("return Result.success(menuService.buildMenuTree(menuService.list()));",
             "return Result.success(menuService.listMenuTreeVOs());"),
            ("public Result<List<SysMenu>> getUserMenus(", "public Result<List<SysMenuVO>> getUserMenus("),
            ("return Result.success(menuService.buildMenuTree(menuService.selectMenusByUserId(userId)));",
             "return Result.success(menuService.listMenuTreeVOsByUserId(userId));"),
            ("public Result<SysMenu> getById(", "public Result<SysMenuVO> getById("),
            ("return Result.success(menuService.getById(id));", "return Result.success(menuService.getMenuVOById(id));"),
            ("public Result<List<SysMenu>> getCurrentUserMenus(", "public Result<List<SysMenuVO>> getCurrentUserMenus("),
            ("return Result.success(menuService.buildMenuTree(menuService.selectMenusByUserId(user.getUserId())));",
             "return Result.success(menuService.listMenuTreeVOsByUserId(user.getUserId()));"),
        ],
    ),
    (
        r"system\controller\SysOperLogController.java",
        "import com.card.learn.module.system.model.entity.SysOperLog;\n",
        "import com.card.learn.module.system.model.vo.SysOperLogVO;\n",
        [
            ("public Result<Page<SysOperLog>> page(", "public Result<Page<SysOperLogVO>> page("),
            ("return Result.success(operLogService.pageLogs(queryDTO));",
             "return Result.success(operLogService.pageLogVOs(queryDTO));"),
            ("public Result<SysOperLog> getById(", "public Result<SysOperLogVO> getById("),
            ("return Result.success(operLogService.getById(id));",
             "return Result.success(operLogService.getLogVOById(id));"),
        ],
    ),
    (
        r"system\controller\SysRequestLogController.java",
        "import com.card.learn.module.system.model.entity.SysRequestLog;\n",
        "import com.card.learn.module.system.model.vo.SysRequestLogVO;\n",
        [
            ("public Result<PageResultVO<SysRequestLog>> pageLogs(",
             "public Result<PageResultVO<SysRequestLogVO>> pageLogs("),
            ("Page<SysRequestLog> page = requestLogService.pageLogs(queryDTO);",
             "Page<SysRequestLogVO> page = requestLogService.pageLogVOs(queryDTO);"),
            ("public Result<SysRequestLog> getLogById(", "public Result<SysRequestLogVO> getLogById("),
            ("SysRequestLog log = requestLogService.getById(id);",
             "SysRequestLogVO log = requestLogService.getLogVOById(id);"),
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


def main():
    changed = 0
    for rel, old_imp, new_imp, pairs in JOBS:
        path = os.path.join(BASE, rel)
        if not os.path.exists(path):
            print("MISSING", rel)
            continue
        text = read(path)
        original = text
        if old_imp in text:
            text = text.replace(old_imp, new_imp, 1)
        else:
            print("IMPORT NOT FOUND", rel, repr(old_imp.strip()))
        for old, new in pairs:
            if old in text:
                text = text.replace(old, new)
            else:
                print("  SNIPPET NOT FOUND", rel, "->", old[:70])
        if text != original:
            write(path, text)
            changed += 1
            print("OK", rel)
        else:
            print("NOCHANGE", rel)
    print("TOTAL CHANGED:", changed)


if __name__ == "__main__":
    sys.exit(main())
