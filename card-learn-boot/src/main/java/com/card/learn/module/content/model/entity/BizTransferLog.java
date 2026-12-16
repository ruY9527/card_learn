package com.card.learn.module.content.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 批量导入导出审计记录实体（v1.7）
 */
@Data
@TableName("biz_transfer_log")
public class BizTransferLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String direction;

    private String format;

    private String scopeType;

    private Long scopeId;

    private String fileName;

    private Integer totalCount;

    private Integer insertedCount;

    private Integer updatedCount;

    private Integer skippedCount;

    private Integer failedCount;

    private String summaryJson;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
