package com.card.learn.module.learning.mapper;

import com.card.learn.module.learning.model.vo.SmartReviewCardVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 智能复习引擎 Mapper（队列查询、顺延分散更新、到期计数）
 */
@Mapper
public interface SmartReviewMapper {

    /**
     * 查询用户截至 endTime 的待复习卡片（含卡片信息与薄弱点激活标记）
     */
    List<SmartReviewCardVO> selectDueCardsForQueue(@Param("userId") Long userId,
                                                   @Param("endTime") LocalDateTime endTime);

    /**
     * 更新用户某卡片的下次复习时间
     */
    int updateNextReviewTime(@Param("userId") Long userId,
                            @Param("cardId") Long cardId,
                            @Param("nextReviewTime") LocalDateTime nextReviewTime);

    /**
     * 统计用户截至 endTime 的待复习卡片数
     */
    int countDueByUser(@Param("userId") Long userId, @Param("endTime") LocalDateTime endTime);
}
