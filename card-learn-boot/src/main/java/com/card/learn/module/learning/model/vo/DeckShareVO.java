package com.card.learn.module.learning.model.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 分享码预览（仅公开卡组）
 */
@Data
public class DeckShareVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deckId;
    private String deckName;
    private String description;
    private String coverTheme;
    private Integer cloneCount;
    private int cardCount;
    private List<DeckCardVO> sampleCards = new ArrayList<DeckCardVO>();
}
