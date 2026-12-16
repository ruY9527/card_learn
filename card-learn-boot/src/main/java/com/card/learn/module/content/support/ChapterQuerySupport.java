package com.card.learn.module.content.support;

import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.model.entity.BizChapter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 章节派生查询支撑组件：被章节服务与卡片查询服务共用，避免两者循环依赖。
 */
@Component
@RequiredArgsConstructor
public class ChapterQuerySupport {

    private final BizChapterMapper chapterMapper;

    /**
     * 取指定科目下某章节及其全部子孙章节 ID；chapterId 为空时返回空列表。
     */
    public List<Long> descendantIds(Long subjectId, Long chapterId) {
        if (chapterId == null) {
            return java.util.Collections.emptyList();
        }
        List<BizChapter> chapters = chapterMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<BizChapter>lambdaQuery()
                        .eq(BizChapter::getSubjectId, subjectId)
                        .orderByAsc(BizChapter::getOrderNum));
        return ChapterTreeBuilder.collectDescendantIds(chapters, chapterId);
    }

    /**
     * 科目下全部有效章节。
     */
    public List<BizChapter> listBySubject(Long subjectId) {
        return chapterMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<BizChapter>lambdaQuery()
                        .eq(BizChapter::getSubjectId, subjectId)
                        .orderByAsc(BizChapter::getOrderNum));
    }
}
