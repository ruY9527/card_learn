package com.card.learn.module.learning.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.vo.SubjectWrongCountVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 自动错题本查询Mapper（动态归集，无冗余存储）
 */
@Mapper
public interface WrongBookMapper {

    /** 分页查询错题卡片 */
    Page<WrongCardVO> selectWrongCards(Page<WrongCardVO> page,
                                       @Param("userId") Long userId,
                                       @Param("subjectId") Long subjectId,
                                       @Param("chapterId") Long chapterId,
                                       @Param("sortBy") String sortBy);

    /** 错题总数 */
    int countWrongCards(@Param("userId") Long userId);

    /** 按科目分布的错题数 */
    List<SubjectWrongCountVO> selectSubjectCounts(@Param("userId") Long userId);

    /** 今日已掌握且连续失败归零的卡片数（作为“今日已消灭错题”） */
    int countDismissedToday(@Param("userId") Long userId);

    /** 手动移出错题本：重置连续失败数并标记为掌握 */
    int resetFailStreak(@Param("userId") Long userId, @Param("cardId") Long cardId);
}
