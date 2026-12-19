package com.card.learn.module.learning.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户自定义卡组（v1.6）
 */
@Data
@TableName("biz_user_deck")
public class BizUserDeck implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "deck_id", type = IdType.AUTO)
    private Long deckId;

    private Long userId;

    private String deckName;

    private String description;

    /** 封面主题色标识 */
    private String coverTheme;

    /** 是否公开：0私密 1公开 */
    private Integer isPublic;

    private String shareCode;

    private Integer cloneCount;

    /** 主关联科目ID（v2.1 广场筛选） */
    private Long subjectId;

    /** 平均评分 0-5（v2.1） */
    private java.math.BigDecimal ratingAvg;

    /** 评分人数（v2.1） */
    private Integer ratingCount;

    /** 订阅人数（v2.1） */
    private Integer subscriberCount;

    /** 卡组内容版本号（v2.1 增量同步） */
    private Integer contentVersion;

    @TableLogic
    private String delFlag;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
