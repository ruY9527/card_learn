package com.card.learn.module.content.model.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流水线任务列表项 VO（v1.7）
 */
@Data
public class PipelineJobVO {

    private Long jobId;

    private String bookSlug;

    private String sourceFileName;

    private Long fileSizeBytes;

    private Long subjectId;

    private String subjectName;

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

    private String errorMsg;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
