package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 标签VO（字段与 BizTag 实体完全一致，仅用于对外返回）
 */
@Data
public class BizTagVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long tagId;

    private String tagName;

    private Long subjectId;

    private Long createBy;

    private Long updateBy;
}
