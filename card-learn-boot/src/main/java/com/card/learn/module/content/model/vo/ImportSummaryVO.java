package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量入库/提交汇总 VO（Phase 2 & Phase 3 共用）
 */
@Data
public class ImportSummaryVO {

    private Integer total = 0;

    private Integer inserted = 0;

    private Integer updated = 0;

    private Integer skipped = 0;

    private Integer drafted = 0;

    private Integer failed = 0;

    private Integer chaptersCreated = 0;

    private Integer tagsCreated = 0;

    private List<String> errors = new ArrayList<String>();
}
