"""Stage 2 测试：标题树面包屑注入、噪声剥离、超长段落不破坏表格与公式。"""

from book_pipeline.config import PipelineConfig
from book_pipeline.stage2_chunk import (
    chunk_markdown,
    filter_noise,
    is_skip_chapter,
    split_atomic_blocks,
    split_long_content,
)


def test_heading_tree_breadcrumb_injection():
    md = """# 内科护理学

## 第二章 循环系统疾病

### 第二节 心力衰竭

左心衰竭的典型临床表现包括呼吸困难。

#### 一、慢性心力衰竭

慢性心力衰竭是心血管疾病的终末期表现。
"""
    chunks = chunk_markdown(md, book_title="内科护理学", max_chars=2500)
    assert chunks, "应当产生切块"
    # 顶层章节 + 子章节均带完整面包屑
    paths = [c.chapter_path for c in chunks]
    assert ["内科护理学", "第二章 循环系统疾病", "第二节 心力衰竭"] in paths
    assert ["内科护理学", "第二章 循环系统疾病", "第二节 心力衰竭", "一、慢性心力衰竭"] in paths
    # 每个 chunk 正文都含 [章节路径] 面包屑
    for c in chunks:
        assert c.content.startswith("[章节路径]")
        assert " > ".join(c.chapter_path) in c.content


def test_noise_stripping_preface_ad_and_exam_marks():
    md = """# 前言

这本书的前言部分有很多备考规划与广告内容，不应进入切块。

# 第一章 概述

本节是真正的考点正文，讲解网络的功能。

【真题举例】
这是一道真题例题，应当被整体剥离掉。
选项A 选项B

考研复习请下载博傲有课 APP，免费直播讲解。[中山大学选择题]

计算机网络的功能包括数据通信。
"""
    chunks = chunk_markdown(md, book_title="教材", max_chars=2500)
    all_content = "\n".join(c.content for c in chunks)
    # 前言整节跳过
    assert "这本书的前言部分" not in all_content
    assert not any(c.chapter_path == ["前言"] for c in chunks)
    # 真题块剥离
    assert "选项A 选项B" not in all_content
    # 广告与院校标注剥离
    assert "博傲有课" not in all_content
    assert "免费直播" not in all_content
    assert "中山大学" not in all_content
    # 真实正文保留
    assert "数据通信" in all_content


def test_page_range_from_page_markers():
    """Markdown 中的 <!-- page N --> 应映射为 chunk 的 page_range，且正文不含标记。"""
    md = """# 教材

<!-- page 1 -->
## 第一章 概述

第一节正文内容，讲解计算机网络的基本概念与功能。

<!-- page 2 -->

第二节正文内容，继续讲解网络协议的分层结构。

<!-- page 3 -->
<!-- page 4 -->
## 第二章 协议

协议章节的正文讲解 TCP/IP 各层协议职责。
"""
    chunks = chunk_markdown(md, book_title="教材")
    all_pages = [c.page_range for c in chunks]
    # 页码标记在标题之前时随首行正文注入；同一节内的标记按集合合并
    assert all(p for p in all_pages), all_pages
    assert {1, 2} <= set(all_pages[0]), all_pages
    # 第二章的正文在 page 3/4 标记下，page_range 应含 3 和 4
    assert set(all_pages[-1]) == {3, 4}, all_pages
    for c in chunks:
        assert "<!-- page" not in c.content, "正文不应残留页码注释"


def test_custom_skip_chapter_patterns():
    """自定义 skip_chapter_patterns 应通过 config 生效。"""
    md = """# 附录A 常用缩写

这里是附录内容，默认会被跳过。

# 第三章 核心考点

这是核心考点正文，应当保留。
"""
    config = PipelineConfig(skip_chapter_patterns=[r"附录"])
    chunks = chunk_markdown(md, book_title="教材", config=config)
    all_content = "\n".join(c.content for c in chunks)
    assert "这里是附录内容" not in all_content
    assert "核心考点正文" in all_content

    # 传入自定义规则只匹配「习题解答」时，附录正文应保留，习题解答被跳过
    md2 = """# 附录B 术语表

这里是附录内容，应当保留。

# 习题解答

这里是习题内容，应当跳过。
"""
    config2 = PipelineConfig(skip_chapter_patterns=[r"习题解答"])
    chunks2 = chunk_markdown(md2, book_title="教材", config=config2)
    content2 = "\n".join(c.content for c in chunks2)
    assert "这里是附录内容" in content2
    assert "这里是习题内容" not in content2


def test_is_skip_chapter():
    assert is_skip_chapter("前言")
    assert is_skip_chapter("## 参考文献")
    assert is_skip_chapter("备考指南与复习计划")
    assert not is_skip_chapter("第一章 概述")


def test_filter_noise_inline_school_tag():
    text = "临床表现包括水肿[南方医科大学选择题]和颈静脉怒张。"
    out = filter_noise(text)
    assert "南方医科大学" not in out
    assert "水肿" in out and "颈静脉怒张" in out


def test_atomic_blocks_table_and_formula_not_split():
    text = """段落一，这里是普通文字内容。

| 特性 | OSI | TCP/IP |
|------|-----|--------|
| 层数 | 7层 | 4层 |
| 严格性 | 严格分层 | 灵活分层 |

段落二，继续讲解其他内容。

$$
E = mc^2 \\
a^2 + b^2 = c^2
$$

段落三，最后收尾。
"""
    blocks = split_atomic_blocks(text)
    kinds = [b.kind for b in blocks]
    assert "table" in kinds
    assert "formula" in kinds
    table = next(b.text for b in blocks if b.kind == "table")
    formula = next(b.text for b in blocks if b.kind == "formula")
    assert table.count("|") == 16  # 4 行 × 每行首尾各 1 个分隔符（3 列 = 4 个 |）
    assert "$$" in formula and "E = mc^2" in formula


def test_split_long_content_preserves_table_and_formula():
    """切块时必须保证表格行与 $$ 公式块完整地落在同一子块。"""
    long_text = """这是一段非常长的正文内容，用于测试超长小块切分时是否会破坏结构与语义完整性。" * 3

| 症状 | 左心衰竭 | 右心衰竭 |
|------|----------|----------|
| 呼吸困难 | 有 | 无 |
| 水肿 | 无 | 有 |

$$ \\frac{dP}{dt} = \\rho g h $$

这是公式之后的最后一段正文内容，用于确认切分边界没有错误。
"""
    parts = split_long_content(long_text, max_chars=120, overlap_sentences=1)
    assert len(parts) >= 2, "长文本应当被切成多块"
    joined = "\n\n".join(parts)
    # 表格整体出现在某一块中，且分隔行完整
    table_part = [p for p in parts if "| 症状 |" in p]
    assert len(table_part) == 1, "表格不应被拆到多个块"
    assert "|------|----------|----------|" in table_part[0]
    assert "| 呼吸困难 | 有 | 无 |" in table_part[0]
    # 公式块整体出现在某一块中
    formula_part = [p for p in parts if "$$" in p]
    assert len(formula_part) == 1, "公式块不应被拆开"
    assert formula_part[0].count("$$") == 2
    # 所有原文关键信息都还在
    assert "呼吸困难" in joined and "水肿" in joined
