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
 * 教材抽卡异步任务实体（v1.7）
 */
@Data
@TableName("biz_pipeline_job")
public class BizPipelineJob implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "job_id", type = IdType.AUTO)
    private Long jobId;

    private String bookSlug;

    private String sourceFileName;

    private String sourceFilePath;

    private Long fileSizeBytes;

    private Long subjectId;

    private String parserMode;

    private Integer enableJudge;

    private String status;

    private String currentStage;

    private Integer progressPercent;

    private Integer totalChunks;

    private Integer passedCount;

    private Integer reviewCount;

    private Integer rejectedCount;

    private Integer committedCount;

    private String qaReportMd;

    private String errorMsg;

    private Long createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
