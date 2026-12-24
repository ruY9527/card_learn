package com.card.learn.module.learning.model.vo;

import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 真题试卷批量导入 Dry-Run 预演结果（v3.1）
 */
@Data
public class ExamPaperImportPreviewVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private String previewToken;
    private String detectedFormat;
    private PaperMeta meta;
    private int totalCount;
    private int errorCount;
    private List<RowError> errors = new ArrayList<RowError>();
    private List<ExamQuestionSaveDTO> previewItems = new ArrayList<ExamQuestionSaveDTO>();
    private String createdAt;

    @Data
    public static class PaperMeta implements Serializable {
        private static final long serialVersionUID = 1L;
        private String title;
        private Long subjectId;
        private Integer examYear;
        private String paperType;
        private Integer durationMinutes;
        private String status;
    }

    @Data
    public static class RowError implements Serializable {
        private static final long serialVersionUID = 1L;
        /** 从 1 开始的题目序号 */
        private int questionNo;
        private String field;
        private String message;
    }
}
