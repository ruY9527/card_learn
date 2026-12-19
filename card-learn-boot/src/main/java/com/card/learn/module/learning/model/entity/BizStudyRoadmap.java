package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 自适应备考路线图主表实体（v1.9）
 */
@Data
@TableName("biz_study_roadmap")
public class BizStudyRoadmap implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "roadmap_id", type = IdType.AUTO)
    private Long roadmapId;

    private Long userId;

    private String title;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate targetExamDate;

    private String subjectIdsJson;

    private Integer dailyNewCards;

    private Integer dailyMinutes;

    private Integer sprintReserveDays;

    private Integer totalTargetCards;

    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastReplannedAt;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
