package com.card.learn.module.content.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 卡片语义向量与词法索引实体（v2.0）
 */
@Data
@TableName("biz_card_embedding")
public class BizCardEmbedding implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "card_id", type = IdType.INPUT)
    private Long cardId;

    private Long subjectId;
    private String contentHash;
    private String modelName;
    private Integer dimensions;
    private String vectorJson;
    private String keywordsJson;
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
