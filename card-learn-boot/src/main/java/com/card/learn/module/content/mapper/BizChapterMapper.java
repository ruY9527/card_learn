package com.card.learn.module.content.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.vo.ChapterStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 章节目录树Mapper（全部 SQL 位于 mapper/content/BizChapterMapper.xml）
 */
@Mapper
public interface BizChapterMapper extends BaseMapper<BizChapter> {

    /**
     * 按用户维度聚合每个章节的卡片统计
     */
    List<ChapterStatVO> selectChapterStats(@Param("userId") Long userId);

    /**
     * 删除章节时清空其下卡片的 chapter_id（保留卡片本身）
     */
    int clearCardsChapter(@Param("chapterId") Long chapterId);
}
