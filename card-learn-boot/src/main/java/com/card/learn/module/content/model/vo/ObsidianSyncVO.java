package com.card.learn.module.content.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Obsidian 增量同步差异预演/执行结果 VO（v3.4）
 */
@Data
public class ObsidianSyncVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Boolean dryRun;
    private Integer createCount;
    private Integer updateCount;
    private Integer unchangedCount;
    private Integer invalidCount;
    private Integer appliedCount;
    private List<Item> items = new ArrayList<Item>();

    @Data
    public static class Item implements Serializable {
        private static final long serialVersionUID = 1L;
        private Long cardId;
        private Long subjectId;
        private String chapter;
        private String cardType;
        private List<String> tags = new ArrayList<String>();
        private String contentHash;
        private String action;
        private String reason;
    }
}
