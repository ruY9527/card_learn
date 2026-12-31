package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 统一题库批量导入请求 DTO（支持 JSON / Markdown，v7.3）
 */
@Data
public class QuestionImportDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** JSON / MARKDOWN */
    private String format;

    /** 默认所属科目 ID（条目未显式指定时使用） */
    private Long defaultSubjectId;

    /** 默认题源 ID（条目未显式指定时使用） */
    private Long defaultSourceId;

    /** 原始导入文本（JSON 数组字符串或 Markdown 文本） */
    private String rawContent;

    /** 提交时可选择直接传预演解析后的结构化列表 */
    private List<QuestionSaveDTO> items;

    /** 导入后是否自动为每道新题生成待审智能推卡建议 */
    private Boolean autoSuggestCards;
}
