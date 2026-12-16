package com.card.learn.module.content.support;

import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.vo.ChapterAutoMatchVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 标签 → 章节自动匹配算法（纯静态，便于单测）。
 */
public final class ChapterAutoMatchHelper {

    private ChapterAutoMatchHelper() {}

    /**
     * 按「标签名与章节名互相包含」给出最佳匹配；dryRun=false 时标记 applied=true 由调用方落库。
     */
    public static List<ChapterAutoMatchVO> match(List<BizChapter> chapters,
                                                 List<BizCard> cards,
                                                 Map<Long, List<String>> tagNamesByCard,
                                                 boolean dryRun) {
        if (chapters == null || chapters.isEmpty() || cards == null || cards.isEmpty()) {
            return Collections.emptyList();
        }
        List<ChapterAutoMatchVO> result = new ArrayList<ChapterAutoMatchVO>();
        for (BizCard card : cards) {
            if (card == null || card.getCardId() == null) {
                continue;
            }
            List<String> tagNames = tagNamesByCard == null ? null : tagNamesByCard.get(card.getCardId());
            Match best = best(chapters, tagNames);
            if (best == null) {
                continue;
            }
            ChapterAutoMatchVO vo = new ChapterAutoMatchVO();
            vo.setCardId(card.getCardId());
            vo.setFrontContent(abbreviate(card.getFrontContent()));
            vo.setSuggestedChapterId(best.chapter.getChapterId());
            vo.setSuggestedChapterName(best.chapter.getChapterName());
            vo.setMatchedTagName(best.tagName);
            vo.setApplied(!dryRun);
            result.add(vo);
        }
        return result;
    }

    private static Match best(List<BizChapter> chapters, List<String> tagNames) {
        if (tagNames == null || tagNames.isEmpty()) {
            return null;
        }
        Match best = null;
        for (BizChapter chapter : chapters) {
            String chapterName = chapter == null || chapter.getChapterName() == null
                    ? "" : chapter.getChapterName().trim();
            if (chapterName.length() == 0) {
                continue;
            }
            String lowerChapter = chapterName.toLowerCase();
            for (String tagName : tagNames) {
                if (tagName == null || tagName.trim().length() == 0) {
                    continue;
                }
                String lowerTag = tagName.trim().toLowerCase();
                if (lowerTag.contains(lowerChapter) || lowerChapter.contains(lowerTag)) {
                    int score = Math.min(lowerTag.length(), lowerChapter.length());
                    if (best == null || score > best.score) {
                        best = new Match(chapter, tagName.trim(), score);
                    }
                }
            }
        }
        return best;
    }

    private static String abbreviate(String content) {
        if (content == null) {
            return "";
        }
        return content.length() <= 80 ? content : content.substring(0, 80) + "...";
    }

    /** 内部匹配结果 */
    private static class Match {
        private final BizChapter chapter;
        private final String tagName;
        private final int score;

        private Match(BizChapter chapter, String tagName, int score) {
            this.chapter = chapter;
            this.tagName = tagName;
            this.score = score;
        }
    }
}
