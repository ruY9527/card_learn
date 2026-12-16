package com.card.learn.module.learning.quiz;

import com.card.learn.module.content.model.entity.BizCard;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 组卷候选池：由 Service 按策略从数据库装载，Generator 只做纯策略选择。
 */
@Data
public class QuizCandidatePool {

    /** 错题本 + 薄弱点卡片 */
    private List<BizCard> weakCards = new ArrayList<BizCard>();

    /** 同科目低熟练度卡片（薄弱优先模式补足用） */
    private List<BizCard> lowProficiencyCards = new ArrayList<BizCard>();

    /** 指定章节（含子章节）卡片 */
    private List<BizCard> chapterCards = new ArrayList<BizCard>();

    /** 指定卡组或收藏夹卡片 */
    private List<BizCard> deckCards = new ArrayList<BizCard>();

    /** 随机池（全科目或指定科目） */
    private List<BizCard> randomCards = new ArrayList<BizCard>();
}
