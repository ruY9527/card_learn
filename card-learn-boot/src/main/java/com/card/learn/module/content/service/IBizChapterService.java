package com.card.learn.module.content.service;

import com.card.learn.module.content.model.dto.ChapterAssignDTO;
import com.card.learn.module.content.model.dto.ChapterAutoMatchDTO;
import com.card.learn.module.content.model.dto.ChapterDTO;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.vo.ChapterAutoMatchVO;
import com.card.learn.module.content.model.vo.ChapterTreeVO;

import java.util.List;

/**
 * 章节目录树服务
 */
public interface IBizChapterService {

    /** 科目章节树（登录态附带掌握率聚合） */
    List<ChapterTreeVO> tree(Long subjectId, Long userId);

    /** 新增章节 */
    Long createChapter(ChapterDTO dto, Long userId);

    /** 修改章节 */
    void updateChapter(ChapterDTO dto, Long userId);

    /** 删除章节（有子章节则拒绝；卡片 chapter_id 置空） */
    void deleteChapter(Long chapterId);

    /** 批量归类卡片 */
    int assignCards(ChapterAssignDTO dto);

    /** 标签自动匹配章节建议；dryRun=false 时落库 */
    List<ChapterAutoMatchVO> autoMatch(ChapterAutoMatchDTO dto);

    /** 按关键词分页搜索章节（仅投影基础字段，供统一搜索调用） */
    List<BizChapter> searchChapters(String keyword, Long subjectId, int limit);
}
