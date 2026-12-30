package com.card.learn.module.content.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 卡片扩展资料表（v6.7：文章 / 视频 / 官方文档外链与提炼摘要）
 */
@Data
@TableName("biz_card_resource")
public class BizCardResource implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "resource_id", type = IdType.AUTO)
    private Long resourceId;

    /** 关联卡片ID */
    private Long cardId;

    /** 资料类型：ARTICLE / VIDEO / DOC */
    private String resourceType;

    /** 资料标题 */
    private String title;

    /** 外链URL（仅允许 http/https） */
    private String url;

    /** 平台标识：BILIBILI / YOUTUBE / ZHIHU / JUEJIN / CSDN / GITHUB / MDN / DOCS / WEB */
    private String platform;

    /** 视频空降时间戳（秒） */
    private Integer startSeconds;

    /** 从外链抓取或AI提炼的知识要点摘要 */
    private String extractedSummary;

    /** 可见范围：PUBLIC(公共精选) / PRIVATE(个人补充) */
    private String scope;

    /** 创建人ID */
    private Long createBy;

    /** 排序号（升序） */
    private Integer sortOrder;

    /** 连通性巡检状态：OK / BROKEN / UNKNOWN */
    private String linkStatus;

    /** 最近一次连通性检测时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastCheckedAt;

    /** 逻辑删除标志 */
    @TableLogic
    private String delFlag;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
