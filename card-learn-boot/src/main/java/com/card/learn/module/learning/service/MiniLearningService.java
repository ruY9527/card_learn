package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.dto.CardStudyHistoryQueryDTO;
import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.learning.model.dto.MiniProgressDTO;
import com.card.learn.module.learning.model.dto.StudiedCardQueryDTO;
import com.card.learn.module.learning.model.vo.CardStudyHistoryVO;
import com.card.learn.module.learning.model.vo.StudiedCardVO;
import com.card.learn.module.learning.model.vo.SubjectStatsVO;
import com.card.learn.module.learning.model.vo.UserStatsVO;

import java.util.List;

/**
 * 小程序学习服务（进度、统计、复习与学习历史）
 */
public interface MiniLearningService {

    /**
     * 获取科目学习统计
     *
     * @param subjectId 科目ID
     * @param userId    用户ID字符串，可为空（游客）
     */
    SubjectStatsVO getSubjectStats(Long subjectId, String userId);

    /**
     * 更新学习进度
     */
    void updateProgress(MiniProgressDTO dto);

    /**
     * 获取学习统计
     *
     * @param userId 用户ID，可为空（游客）
     */
    UserStatsVO getUserStats(Long userId);

    /**
     * 获取待复习卡片
     *
     * @param userId 用户ID，可为空（游客）
     */
    List<MiniCardDTO> listReviewCards(Long userId);

    /**
     * 分页获取用户学习过的卡片列表
     */
    Page<StudiedCardVO> pageStudiedCards(StudiedCardQueryDTO queryDTO);

    /**
     * 获取某张卡片的学习历史记录
     */
    CardStudyHistoryVO getCardStudyHistory(Long cardId, CardStudyHistoryQueryDTO queryDTO);
}
