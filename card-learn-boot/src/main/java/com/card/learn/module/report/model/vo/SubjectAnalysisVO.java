package com.card.learn.module.report.model.vo;

import lombok.Data;

/**
 * 科目分析VO（v6.9 补充专业名、已学数与已学掌握率，消除口径歧义）
 */
@Data
public class SubjectAnalysisVO {

    /** 科目ID */
    private Long subjectId;

    /** 科目名称 */
    private String subjectName;

    /** 所属专业/方向名称 */
    private String majorName;

    /** 总卡片数 */
    private Integer totalCards;

    /** 已学卡片数（已掌握 + 模糊） */
    private Integer studied;

    /** 模糊待巩固数 */
    private Integer fuzzy;

    /** 已掌握数 */
    private Integer mastered;

    /** 薄弱点数 */
    private Integer weakPoints;

    /** 题库覆盖率（已掌握 / 总卡片数 %） */
    private Integer masteryRate;

    /** 已学掌握率（已掌握 / 已学卡片数 %，与顶部掌握率趋势同口径） */
    private Integer learnedMasteryRate;
}
