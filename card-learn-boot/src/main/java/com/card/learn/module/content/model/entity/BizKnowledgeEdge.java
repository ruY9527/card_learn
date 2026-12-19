package com.card.learn.module.content.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 知识点关联图谱边实体（v2.0）
 */
@Data
@TableName("biz_knowledge_edge")
public class BizKnowledgeEdge implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "edge_id", type = IdType.AUTO)
    private Long edgeId;

    private Long subjectId;
    private Long sourceCardId;
    private Long targetCardId;
    private String edgeType;
    private BigDecimal weight;
    private String reason;
    private String sourceType;
    private String auditStatus;
    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
