package com.card.learn.module.question.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 从统一题库挑题组卷导入试卷 DTO（v7.3）
 */
@Data
public class PaperImportFromBankDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<Long> questionIds;

    private BigDecimal defaultScore;

    private String sectionTitle;
}
