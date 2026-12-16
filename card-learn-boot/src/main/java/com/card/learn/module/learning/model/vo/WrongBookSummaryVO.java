package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 错题本概览
 */
@Data
public class WrongBookSummaryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int totalCount;
    private int todayDismissed;
    private List<SubjectWrongCountVO> subjectCounts = new ArrayList<SubjectWrongCountVO>();
}
