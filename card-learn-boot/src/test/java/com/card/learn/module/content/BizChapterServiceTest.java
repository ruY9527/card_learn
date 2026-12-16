package com.card.learn.module.content;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.vo.ChapterAutoMatchVO;
import com.card.learn.module.content.model.vo.ChapterStatVO;
import com.card.learn.module.content.model.vo.ChapterTreeVO;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.IBizCardTagService;
import com.card.learn.module.content.service.IBizTagService;
import com.card.learn.module.content.service.impl.BizChapterServiceImpl;
import com.card.learn.module.content.support.ChapterAutoMatchHelper;
import com.card.learn.module.content.support.ChapterTreeBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 章节服务单元测试：树构建、父节点进度聚合、删章解绑卡片、标签自动匹配 dryRun。
 */
@ExtendWith(MockitoExtension.class)
class BizChapterServiceTest {

    @Mock
    private BizChapterMapper chapterMapper;

    @Mock
    private IBizCardService cardService;

    @Mock
    private IBizCardTagService cardTagService;

    @Mock
    private IBizTagService tagService;

    private BizChapterServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BizChapterServiceImpl(chapterMapper, cardService, cardTagService, tagService);
    }

    private BizChapter chapter(long id, long parentId, String name, int order) {
        BizChapter c = new BizChapter();
        c.setChapterId(id);
        c.setSubjectId(10L);
        c.setParentId(parentId);
        c.setChapterName(name);
        c.setOrderNum(order);
        c.setDelFlag("0");
        return c;
    }

    private ChapterStatVO stat(long id, int total, int mastered, int due) {
        ChapterStatVO s = new ChapterStatVO();
        s.setChapterId(id);
        s.setTotalCards(total);
        s.setMasteredCards(mastered);
        s.setDueCards(due);
        return s;
    }

    @Test
    void tree_parentAggregatesChildStats() {
        when(chapterMapper.selectList(any())).thenReturn(Arrays.asList(
                chapter(1L, 0L, "第一章", 1), chapter(2L, 1L, "第一节", 1)));
        when(chapterMapper.selectChapterStats(anyLong())).thenReturn(
                Collections.singletonList(stat(2L, 4, 2, 2)));

        List<ChapterTreeVO> tree = service.tree(10L, 7L);

        assertEquals(1, tree.size());
        ChapterTreeVO root = tree.get(0);
        assertEquals("第一章", root.getChapterName());
        assertEquals(4, root.getTotalCards());
        assertEquals(2, root.getMasteredCards());
        assertEquals(2, root.getDueCards());
        assertEquals(50.0, root.getMasteryRate(), 0.001);
        assertEquals(1, root.getChildren().size());
        assertEquals(4, root.getChildren().get(0).getTotalCards());
    }

    @Test
    void tree_anonymousUserStillReturnsStructure() {
        when(chapterMapper.selectList(any())).thenReturn(Collections.singletonList(chapter(1L, 0L, "第一章", 1)));
        when(chapterMapper.selectChapterStats(-1L)).thenReturn(Collections.emptyList());

        List<ChapterTreeVO> tree = service.tree(10L, null);

        assertEquals(1, tree.size());
        assertEquals(0.0, tree.get(0).getMasteryRate(), 0.001);
    }

    @Test
    void deleteChapter_clearsCardChapterInsteadOfDeletingCards() {
        when(chapterMapper.selectById(1L)).thenReturn(chapter(1L, 0L, "第一章", 1));
        when(chapterMapper.selectCount(any())).thenReturn(0L);

        service.deleteChapter(1L);

        verify(chapterMapper).clearCardsChapter(1L);
        verify(chapterMapper).deleteById(1L);
    }

    @Test
    void deleteChapter_withChildren_isRejected() {
        when(chapterMapper.selectById(1L)).thenReturn(chapter(1L, 0L, "第一章", 1));
        when(chapterMapper.selectCount(any())).thenReturn(1L);

        assertThrows(BusinessException.class, () -> service.deleteChapter(1L));
        verify(chapterMapper, never()).clearCardsChapter(anyLong());
    }

    @Test
    void autoMatchDryRun_previewDoesNotMarkApplied() {
        BizChapter c = chapter(1L, 0L, "计算机网络", 1);
        BizCard card = new BizCard();
        card.setCardId(100L);
        card.setFrontContent("TCP 属于哪一层");
        Map<Long, List<String>> tags = new HashMap<Long, List<String>>();
        tags.put(100L, Collections.singletonList("计算机网络基础"));

        List<ChapterAutoMatchVO> result = ChapterAutoMatchHelper.match(
                Collections.singletonList(c), Collections.singletonList(card), tags, true);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getSuggestedChapterId().longValue());
        assertEquals("计算机网络基础", result.get(0).getMatchedTagName());
        assertEquals(false, result.get(0).isApplied());
    }

    @Test
    void autoMatchConfirm_marksApplied() {
        BizChapter c = chapter(1L, 0L, "计算机网络", 1);
        BizCard card = new BizCard();
        card.setCardId(100L);
        card.setFrontContent("TCP 属于哪一层");
        Map<Long, List<String>> tags = new HashMap<Long, List<String>>();
        tags.put(100L, Collections.singletonList("计算机网络"));

        List<ChapterAutoMatchVO> result = ChapterAutoMatchHelper.match(
                Collections.singletonList(c), Collections.singletonList(card), tags, false);

        assertEquals(true, result.get(0).isApplied());
    }

    @Test
    void collectDescendantIds_includesNestedChildren() {
        List<BizChapter> chapters = Arrays.asList(
                chapter(1L, 0L, "第一章", 1),
                chapter(2L, 1L, "第一节", 1),
                chapter(3L, 2L, "小节", 1),
                chapter(4L, 0L, "第二章", 2));

        List<Long> ids = ChapterTreeBuilder.collectDescendantIds(chapters, 1L);

        assertEquals(3, ids.size());
        assertEquals(Arrays.asList(1L, 2L, 3L), ids);
    }
}
