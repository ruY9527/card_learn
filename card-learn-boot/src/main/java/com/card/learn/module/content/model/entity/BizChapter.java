package com.card.learn.module.content.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 科目章节目录树（v1.6）
 */
@Data
@TableName("biz_chapter")
public class BizChapter implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "chapter_id", type = IdType.AUTO)
    private Long chapterId;

    /** 所属科目ID */
    private Long subjectId;

    /** 父章节ID（0为顶级章） */
    private Long parentId;

    /** 章节名称 */
    private String chapterName;

    /** 同级排序号 */
    private Integer orderNum;

    /** 章节考点简介 */
    private String description;

    /** 删除标志（0正常 2删除） */
    @TableLogic
    private String delFlag;

    private Long createBy;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
