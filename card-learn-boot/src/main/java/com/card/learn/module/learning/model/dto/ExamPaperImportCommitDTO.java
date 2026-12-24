package com.card.learn.module.learning.model.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 真题试卷批量导入确认落库请求（v3.1，管理端）
 */
@Data
public class ExamPaperImportCommitDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 预演令牌（15 分钟内有效，操作人隔离） */
    private String previewToken;

    /** 是否立即发布试卷 */
    private Boolean publishImmediately;
}
