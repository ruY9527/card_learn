import io, os

BASE = r"D:\coding\github_self\card_learn\card-learn-boot\src\main\java\com\card\learn\module"

JF = '    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")'

VOS = [
    # (domain, className, comment, extra imports, [(annotations, type, name)])
    ("system", "SysConfigVO", "系统配置VO（字段与 SysConfig 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "id"),
      ("", "String", "configKey"),
      ("", "String", "configValue"),
      ("", "String", "configName"),
      ("", "String", "configType"),
      ("", "String", "description"),
      (JF, "LocalDateTime", "createTime"),
      (JF, "LocalDateTime", "updateTime"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("system", "SysRoleVO", "角色VO（字段与 SysRole 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "roleId"),
      ("", "String", "roleName"),
      ("", "String", "roleKey"),
      ("", "String", "status"),
      (JF, "LocalDateTime", "createTime"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("system", "SysMenuVO", "菜单VO（字段与 SysMenu 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime", "java.util.List"],
     [("", "Long", "menuId"),
      ("", "String", "menuName"),
      ("", "Long", "parentId"),
      ("", "Integer", "orderNum"),
      ("", "String", "path"),
      ("", "String", "component"),
      ("", "String", "perms"),
      ("", "String", "menuType"),
      ("", "String", "icon"),
      ("", "String", "hidden"),
      (JF, "LocalDateTime", "createTime"),
      ("", "List<SysMenuVO>", "children"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("system", "SysOperLogVO", "操作日志VO（字段与 SysOperLog 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "operId"),
      ("", "String", "title"),
      ("", "Integer", "businessType"),
      ("", "String", "method"),
      ("", "String", "requestMethod"),
      ("", "Integer", "operatorType"),
      ("", "String", "operName"),
      ("", "String", "operUrl"),
      ("", "String", "operParam"),
      ("", "String", "jsonResult"),
      ("", "Integer", "status"),
      ("", "String", "errorMsg"),
      (JF, "LocalDateTime", "operTime"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("system", "SysRequestLogVO", "系统请求日志VO（字段与 SysRequestLog 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "id"),
      ("", "String", "requestMethod"),
      ("", "String", "requestUrl"),
      ("", "String", "className"),
      ("", "String", "methodName"),
      ("", "String", "requestParams"),
      ("", "String", "responseResult"),
      ("", "Long", "executionTime"),
      ("", "String", "status"),
      ("", "String", "errorMsg"),
      ("", "String", "ipAddress"),
      ("", "Long", "userId"),
      ("", "String", "userName"),
      (JF, "LocalDateTime", "createTime"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("content", "BizCardVO", "知识点卡片VO（字段与 BizCard 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "cardId"),
      ("", "Long", "subjectId"),
      ("", "String", "frontContent"),
      ("", "String", "backContent"),
      ("", "Integer", "difficultyLevel"),
      ("", "String", "auditStatus"),
      ("", "Long", "createBy"),
      ("", "Long", "auditUserId"),
      (JF, "LocalDateTime", "auditTime"),
      ("", "String", "auditRemark"),
      ("", "String", "delFlag"),
      (JF, "LocalDateTime", "createTime"),
      (JF, "LocalDateTime", "updateTime"),
      ("", "Long", "updateBy")]),

    ("content", "BizCardDraftVO", "待审卡片草稿VO（字段与 BizCardDraft 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "draftId"),
      ("", "Long", "subjectId"),
      ("", "String", "frontContent"),
      ("", "String", "backContent"),
      ("", "Integer", "difficultyLevel"),
      ("", "Long", "createBy"),
      ("", "String", "tagIds"),
      ("", "String", "auditStatus"),
      ("", "Long", "auditUserId"),
      (JF, "LocalDateTime", "auditTime"),
      ("", "String", "auditRemark"),
      (JF, "LocalDateTime", "createTime"),
      (JF, "LocalDateTime", "updateTime"),
      ("", "Long", "updateBy")]),

    ("content", "BizTagVO", "标签VO（字段与 BizTag 实体完全一致，仅用于对外返回）",
     [],
     [("", "Long", "tagId"),
      ("", "String", "tagName"),
      ("", "Long", "subjectId"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("content", "BizMajorVO", "专业VO（字段与 BizMajor 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "majorId"),
      ("", "String", "majorName"),
      ("", "String", "description"),
      ("", "String", "status"),
      (JF, "LocalDateTime", "createTime"),
      (JF, "LocalDateTime", "updateTime"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("community", "BizFeedbackVO", "用户反馈VO（字段与 BizFeedback 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "id"),
      ("", "Long", "userId"),
      ("", "Long", "cardId"),
      ("", "Long", "majorId"),
      ("", "Long", "subjectId"),
      ("", "String", "type"),
      ("", "Integer", "rating"),
      ("", "String", "content"),
      ("", "String", "contact"),
      ("", "String", "images"),
      ("", "String", "status"),
      ("", "String", "adminReply"),
      (JF, "LocalDateTime", "createTime"),
      (JF, "LocalDateTime", "updateTime"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),

    ("learning", "BizUserProgressVO", "学习进度VO（字段与 BizUserProgress 实体完全一致，仅用于对外返回）",
     ["java.time.LocalDateTime"],
     [("", "Long", "id"),
      ("", "Long", "userId"),
      ("", "Long", "cardId"),
      ("", "Integer", "status"),
      ("", "Double", "easeFactor"),
      ("", "Integer", "repetitions"),
      ("", "Integer", "intervalDays"),
      (JF, "LocalDateTime", "nextReviewTime"),
      (JF, "LocalDateTime", "updateTime"),
      ("", "Long", "createBy"),
      ("", "Long", "updateBy")]),
]


def build(domain, cls, comment, extra_imports, fields):
    pkg = "com.card.learn.module.%s.model.vo" % domain
    lines = ["package %s;" % pkg, ""]
    imports = ["com.fasterxml.jackson.annotation.JsonFormat", "lombok.Data", "", "java.io.Serializable"]
    has_jf = any(a for a, _, _ in fields)
    all_imports = []
    if has_jf:
        all_imports.append("com.fasterxml.jackson.annotation.JsonFormat")
    all_imports.append("lombok.Data")
    all_imports.append("")
    all_imports.append("java.io.Serializable")
    for e in extra_imports:
        all_imports.append(e)
    for imp in all_imports:
        lines.append("" if imp == "" else "import %s;" % imp)
    lines.append("")
    lines.append("/**")
    lines.append(" * %s" % comment)
    lines.append(" */")
    lines.append("@Data")
    lines.append("public class %s implements Serializable {" % cls)
    lines.append("")
    lines.append("    private static final long serialVersionUID = 1L;")
    lines.append("")
    for ann, typ, name in fields:
        if ann:
            lines.append(ann)
        lines.append("    private %s %s;" % (typ, name))
        lines.append("")
    if lines and lines[-1] == "":
        lines.pop()
    lines.append("}")
    lines.append("")
    return "\n".join(lines)


for domain, cls, comment, extra, fields in VOS:
    out_dir = os.path.join(BASE, domain, "model", "vo")
    if not os.path.isdir(out_dir):
        os.makedirs(out_dir)
    path = os.path.join(out_dir, cls + ".java")
    content = build(domain, cls, comment, extra, fields)
    with open(path, "wb") as f:
        f.write(content.encode("utf-8"))
    print("WROTE", path)
