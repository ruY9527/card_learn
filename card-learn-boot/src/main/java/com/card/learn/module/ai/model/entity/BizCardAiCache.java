package com.card.learn.module.ai.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 卡片 AI 伴学共享缓存表
 */
@Data
@TableName("biz_card_ai_cache")
public class BizCardAiCache implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 卡片ID */
    private Long cardId;

    /** 类型: EXPLAIN / COMPARE */
    private String actionType;

    /** 卡片正反面内容 SHA-256 摘要 */
    private String contentHash;

    /** AI 生成的 Markdown 结果 */
    private String resultMarkdown;

    /** 关联卡片ID列表（逗号分隔，COMPARE 使用） */
    private String relatedCardIds;

    /** 生成使用的模型 */
    private String modelName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
