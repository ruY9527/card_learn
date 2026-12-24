package com.card.learn.module.content;

import com.card.learn.module.ai.support.ContentHashUtil;
import com.card.learn.module.content.transfer.ObsidianMarkdownCodec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.4 Obsidian Frontmatter 双向增量同步编解码单测
 */
class ObsidianMarkdownCodecTest {

    private ObsidianMarkdownCodec.SourceCard source(long cardId, String front, String back, String chapter) {
        ObsidianMarkdownCodec.SourceCard c = new ObsidianMarkdownCodec.SourceCard();
        c.setCardId(cardId);
        c.setSubjectId(1L);
        c.setChapter(chapter);
        c.setCardType("QA");
        c.setTags(Arrays.asList("死锁", "进程"));
        c.setFrontContent(front);
        c.setBackContent(back);
        return c;
    }

    @Test
    void exportAndParseRoundTripPreservesHashAndFields() {
        List<ObsidianMarkdownCodec.SourceCard> cards = new ArrayList<ObsidianMarkdownCodec.SourceCard>();
        cards.add(source(101L, "什么是死锁？", "四个必要条件", "第3章 进程"));
        cards.add(source(102L, "页面置换算法", "LRU / FIFO", "第4章 内存"));

        String md = ObsidianMarkdownCodec.exportMarkdown(cards);
        assertTrue(md.contains("cardId: 101"));
        assertTrue(md.contains("contentHash: \""));
        assertTrue(md.contains("tags: [\"死锁\", \"进程\"]"));

        List<ObsidianMarkdownCodec.ObsidianDocument> docs = ObsidianMarkdownCodec.parse(md);
        assertEquals(2, docs.size());
        ObsidianMarkdownCodec.ObsidianDocument first = docs.get(0);
        assertEquals(101L, first.getCardId());
        assertEquals(1L, first.getSubjectId());
        assertEquals("第3章 进程", first.getChapter());
        assertEquals("QA", first.getCardType());
        assertEquals(Arrays.asList("死锁", "进程"), first.getTags());
        assertEquals("什么是死锁？", first.getFrontContent());
        assertEquals("四个必要条件", first.getBackContent());
        assertEquals(ContentHashUtil.hashCard("什么是死锁？", "四个必要条件"), first.getComputedHash());
        assertNull(first.getInvalidReason());
    }

    @Test
    void classifiesUnchangedUpdateCreateAndInvalid() {
        String md = ObsidianMarkdownCodec.exportMarkdown(Arrays.asList(
                source(101L, "未变更正面", "未变更反面", "章节A"),
                source(102L, "已修改正面", "已修改反面", "章节B"),
                source(999L, "新卡正面", "新卡反面", "章节C")
        ));
        List<ObsidianMarkdownCodec.ObsidianDocument> docs = ObsidianMarkdownCodec.parse(md);
        Map<Long, String> existing = new HashMap<Long, String>();
        existing.put(101L, ContentHashUtil.hashCard("未变更正面", "未变更反面"));
        existing.put(102L, ContentHashUtil.hashCard("旧正面", "旧反面"));

        List<ObsidianMarkdownCodec.Classification> list = ObsidianMarkdownCodec.classify(docs, existing);
        assertEquals(3, list.size());
        assertEquals(ObsidianMarkdownCodec.ACTION_UNCHANGED, list.get(0).getAction());
        assertEquals(ObsidianMarkdownCodec.ACTION_UPDATE, list.get(1).getAction());
        assertEquals(ObsidianMarkdownCodec.ACTION_CREATE, list.get(2).getAction());
    }

    @Test
    void detectsTamperedBodyAndBrokenFrontmatterAsInvalid() {
        String md = ObsidianMarkdownCodec.exportMarkdown(Arrays.asList(source(101L, "原正面", "原反面", "章节A")));
        // 篡改正文但保留旧 contentHash
        String tampered = md.replace("原反面", "被篡改的反面");
        List<ObsidianMarkdownCodec.ObsidianDocument> tamperedDocs = ObsidianMarkdownCodec.parse(tampered);
        assertEquals(ObsidianMarkdownCodec.ACTION_INVALID,
                ObsidianMarkdownCodec.classify(tamperedDocs, new HashMap<Long, String>()).get(0).getAction());

        List<ObsidianMarkdownCodec.ObsidianDocument> broken = ObsidianMarkdownCodec.parse("没有 Frontmatter 的正文");
        assertEquals(1, broken.size());
        assertNotNull(broken.get(0).getInvalidReason());
        assertEquals(ObsidianMarkdownCodec.ACTION_INVALID,
                ObsidianMarkdownCodec.classify(broken, new HashMap<Long, String>()).get(0).getAction());
    }

    @Test
    void rejectsDuplicateCardIdInSameBatch() {
        String one = ObsidianMarkdownCodec.exportMarkdown(Arrays.asList(source(101L, "正面", "反面", "A")));
        String md = one + "\n\n<!-- OBSIDIAN_CARD_SEPARATOR -->\n\n" + one;
        List<ObsidianMarkdownCodec.ObsidianDocument> docs = ObsidianMarkdownCodec.parse(md);
        assertEquals(2, docs.size());
        List<ObsidianMarkdownCodec.Classification> list =
                ObsidianMarkdownCodec.classify(docs, new HashMap<Long, String>());
        assertEquals(ObsidianMarkdownCodec.ACTION_CREATE, list.get(0).getAction());
        assertEquals(ObsidianMarkdownCodec.ACTION_INVALID, list.get(1).getAction());
    }
}
