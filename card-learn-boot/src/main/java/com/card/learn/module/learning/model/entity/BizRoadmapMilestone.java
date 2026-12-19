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
 * 备考路线图周章节里程碑实体（v1.9）
 */
@Data
@TableName("biz_roadmap_milestone")
public class BizRoadmapMilestone implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "milestone_id", type = IdType.AUTO)
    private Long milestoneId;

    private Long roadmapId;

    private Integer weekIndex;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;

    private Long subjectId;

    private Long chapterId;

    private String chapterName;

    private Integer targetCards;

    private Integer completedCards;

    private String status;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
