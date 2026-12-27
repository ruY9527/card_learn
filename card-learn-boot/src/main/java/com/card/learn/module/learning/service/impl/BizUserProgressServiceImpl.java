package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.constant.StudyStatus;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.BizUserProgressVO;
import com.card.learn.module.learning.model.vo.DailyLearnTrendVO;
import com.card.learn.module.learning.model.vo.LearningStatsVO;
import com.card.learn.module.learning.model.vo.ProgressStatsVO;
import com.card.learn.module.learning.model.vo.SubjectLearnStatsVO;
import com.card.learn.module.learning.model.vo.UserLearnRankVO;
import com.card.learn.module.learning.service.IBizUserProgressService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户学习进度Service实现
 */
@Service
public class BizUserProgressServiceImpl extends ServiceImpl<BizUserProgressMapper, BizUserProgress>
        implements IBizUserProgressService {

    /** 模糊掌握状态：3 天后复习 */
    private static final int STATUS_VAGUE = 1;
    /** 已掌握状态：7 天后复习 */
    private static final int STATUS_MASTERED = StudyStatus.MASTERED.getCode();
    private static final int REVIEW_DAYS_VAGUE = 3;
    private static final int REVIEW_DAYS_MASTERED = 7;

    @Override
    public LearningStatsVO getOverallStats(Long userId) {
        return baseMapper.selectOverallStats(userId);
    }

    @Override
    public List<DailyLearnTrendVO> getDailyTrend(String startDate, Long userId) {
        return baseMapper.selectDailyTrend(startDate, userId);
    }

    @Override
    public List<UserLearnRankVO> getUserRanking(Integer limit) {
        return baseMapper.selectUserRanking(limit);
    }

    @Override
    public List<SubjectLearnStatsVO> getSubjectStats(Long userId) {
        return baseMapper.selectSubjectStats(userId);
    }

    @Override
    public Long countByCondition(Long userId, Integer minStatus, Integer maxStatus,
                                 LocalDateTime startTime, LocalDateTime endTime) {
        return baseMapper.countByCondition(userId, minStatus, maxStatus, startTime, endTime);
    }

    @Override
    public BizUserProgress getByUserIdAndCardId(Long userId, Long cardId) {
        return baseMapper.selectByUserIdAndCardId(userId, cardId);
    }

    @Override
    public void updateProgress(BizUserProgress progress) {
        progress.setUpdateTime(LocalDateTime.now());
        if (StudyStatus.isLearned(progress.getStatus())) {
            int days = progress.getStatus() == STATUS_VAGUE ? REVIEW_DAYS_VAGUE : REVIEW_DAYS_MASTERED;
            progress.setNextReviewTime(LocalDateTime.now().plusDays(days));
        }
        BizUserProgress existing = lambdaQuery()
                .eq(BizUserProgress::getCardId, progress.getCardId())
                .eq(BizUserProgress::getUserId, progress.getUserId())
                .one();
        if (existing != null) {
            progress.setId(existing.getId());
            updateById(progress);
        } else {
            save(progress);
        }
    }

    @Override
    public List<BizUserProgressVO> listProgressVOs(Long userId) {
        List<BizUserProgress> list = lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .list();
        return BeanConvertUtil.convertList(list, BizUserProgressVO.class);
    }

    @Override
    public List<BizUserProgressVO> listNeedReviewVOs(Long userId) {
        List<BizUserProgress> list = lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .le(BizUserProgress::getNextReviewTime, LocalDateTime.now())
                .list();
        return BeanConvertUtil.convertList(list, BizUserProgressVO.class);
    }

    @Override
    public ProgressStatsVO getProgressStats(Long userId, Long subjectId) {
        long learnedCount = lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .ge(BizUserProgress::getStatus, STATUS_VAGUE)
                .count();
        long masteredCount = lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .eq(BizUserProgress::getStatus, STATUS_MASTERED)
                .count();
        long reviewCount = lambdaQuery()
                .eq(userId != null, BizUserProgress::getUserId, userId)
                .eq(BizUserProgress::getStatus, STATUS_VAGUE)
                .count();

        ProgressStatsVO stats = new ProgressStatsVO();
        stats.setLearnedCount(learnedCount);
        stats.setMasteredCount(masteredCount);
        stats.setReviewCount(reviewCount);
        return stats;
    }

}
