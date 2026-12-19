package com.card.learn.module.community.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 研友小组每日打卡实体（v2.1）
 */
@Data
@TableName("biz_study_group_checkin")
public class BizStudyGroupCheckin implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long groupId;
    private Long userId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkinDate;

    private Integer studiedCards;
    private String note;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
