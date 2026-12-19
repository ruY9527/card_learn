package com.card.learn.module.community.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 研友自习室小组实体（v2.1）
 */
@Data
@TableName("biz_study_group")
public class BizStudyGroup implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "group_id", type = IdType.AUTO)
    private Long groupId;

    private String groupName;
    private String description;
    private Long subjectId;
    private String inviteCode;
    private Long ownerId;
    private Integer maxMembers;
    private Integer memberCount;
    private Integer dailyTargetCards;
    private Integer isPublic;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
