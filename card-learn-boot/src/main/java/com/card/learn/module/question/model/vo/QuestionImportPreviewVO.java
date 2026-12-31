package com.card.learn.module.question.model.vo;

import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量导题预演与提交结果 VO（v7.3）
 */
@Data
public class QuestionImportPreviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer totalParsed;

    private Integer readyCount;

    private Integer duplicateCount;

    private Integer invalidCount;

    private Integer importedCount;

    private Integer suggestedLinksCount;

    private List<ImportItemResult> items;

    @Data
    public static class ImportItemResult implements Serializable {

        private static final long serialVersionUID = 1L;

        private Integer index;

        /** READY / DUPLICATE / INVALID / IMPORTED */
        private String status;

        private String message;

        private QuestionSaveDTO question;
    }
}
