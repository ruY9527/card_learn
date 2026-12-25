package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.MilestoneStatus;
import com.card.learn.common.constant.RoadmapStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.mapper.BizRoadmapMilestoneMapper;
import com.card.learn.module.learning.mapper.BizStudyRoadmapMapper;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.dto.RoadmapCreateDTO;
import com.card.learn.module.learning.model.dto.RoadmapReplanDTO;
import com.card.learn.module.learning.model.entity.BizRoadmapMilestone;
import com.card.learn.module.learning.model.entity.BizStudyRoadmap;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;
import com.card.learn.module.learning.model.vo.RoadmapTodayVO;
import com.card.learn.module.learning.roadmap.AdaptiveRoadmapPlanner;
import com.card.learn.module.learning.roadmap.RoadmapAssembleSupport;
import com.card.learn.module.learning.roadmap.RoadmapDataSupport;
import com.card.learn.module.learning.service.IStudyRoadmapService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 自适应备考路线图服务实现（v1.9 Phase 3）
 */
@Service
@RequiredArgsConstructor
public class StudyRoadmapServiceImpl implements IStudyRoadmapService {

    private final BizStudyRoadmapMapper roadmapMapper;
    private final BizRoadmapMilestoneMapper milestoneMapper;
    private final BizUserProgressMapper progressMapper;
    private final IBizCardService cardService;
    private final RoadmapDataSupport dataSupport;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoadmapDetailVO createRoadmap(Long userId, RoadmapCreateDTO dto) {
        Preconditions.requireUser(userId);
        if (dto == null || dto.getSubjectIds() == null || dto.getSubjectIds().isEmpty()) {
            throw new BusinessException("请至少选择一个备考科目");
        }
        LocalDate examDate = RoadmapAssembleSupport.parseExamDate(dto.getTargetExamDate());
        if (!examDate.isAfter(LocalDate.now())) {
            throw new BusinessException("目标考试日期必须晚于今天");
        }

        List<BizStudyRoadmap> oldActive = roadmapMapper.selectList(
                new LambdaQueryWrapper<BizStudyRoadmap>()
                        .eq(BizStudyRoadmap::getUserId, userId)
                        .eq(BizStudyRoadmap::getStatus, RoadmapStatus.ACTIVE.getCode()));
        for (BizStudyRoadmap old : oldActive) {
            old.setStatus(RoadmapStatus.PAUSED.getCode());
            roadmapMapper.updateById(old);
        }

        int dailyNew = dto.getDailyNewCards() == null ? 20 : Math.max(5, Math.min(100, dto.getDailyNewCards()));
        int dailyMin = dto.getDailyMinutes() == null ? 45 : Math.max(10, Math.min(480, dto.getDailyMinutes()));
        int reserve = dto.getSprintReserveDays() == null ? 14 : Math.max(0, Math.min(60, dto.getSprintReserveDays()));

        List<AdaptiveRoadmapPlanner.ChapterBucket> buckets = dataSupport.buildRemainingBuckets(userId, dto.getSubjectIds());
        AdaptiveRoadmapPlanner.PlanOutput plan = AdaptiveRoadmapPlanner.buildPlan(
                LocalDate.now(), examDate, reserve, dailyNew, buckets);

        BizStudyRoadmap roadmap = new BizStudyRoadmap();
        roadmap.setUserId(userId);
        roadmap.setTitle(dto.getTitle() == null || dto.getTitle().trim().isEmpty()
                ? "考研智能备考路线图" : dto.getTitle().trim());
        roadmap.setTargetExamDate(examDate);
        roadmap.setSubjectIdsJson(RoadmapAssembleSupport.writeSubjectIds(objectMapper, dto.getSubjectIds()));
        roadmap.setDailyNewCards(dailyNew);
        roadmap.setDailyMinutes(dailyMin);
        roadmap.setSprintReserveDays(reserve);
        roadmap.setTotalTargetCards(plan.getTotalTargetCards());
        roadmap.setStatus(RoadmapStatus.ACTIVE.getCode());
        roadmapMapper.insert(roadmap);

        savePlannedMilestones(roadmap.getRoadmapId(), plan.getMilestones());
        return assembleDetail(userId, roadmap, plan.isOverloaded(), plan.getSuggestedDailyNewCards());
    }

    @Override
    public RoadmapDetailVO getActiveRoadmap(Long userId) {
        Preconditions.requireUser(userId);
        BizStudyRoadmap active = findActiveRoadmap(userId);
        return active == null ? null : assembleDetail(userId, active, null, null);
    }

    @Override
    public RoadmapTodayVO getTodayTasks(Long userId) {
        Preconditions.requireUser(userId);
        RoadmapTodayVO vo = new RoadmapTodayVO();
        LocalDateTime todayEnd = LocalDate.now().atTime(23, 59, 59);
        Long dueReview = progressMapper.selectCount(new LambdaQueryWrapper<BizUserProgress>()
                .eq(BizUserProgress::getUserId, userId)
                .le(BizUserProgress::getNextReviewTime, todayEnd));
        vo.setTodayDueReviewCount(dueReview == null ? 0 : dueReview.intValue());

        BizStudyRoadmap active = findActiveRoadmap(userId);
        if (active == null) {
            vo.setHasActiveRoadmap(Boolean.FALSE);
            return vo;
        }

        RoadmapDetailVO detail = assembleDetail(userId, active, null, null);
        vo.setHasActiveRoadmap(Boolean.TRUE);
        vo.setRoadmapId(active.getRoadmapId());
        vo.setRoadmapTitle(active.getTitle());
        vo.setDaysToExam(detail.getDaysToExam());
        vo.setDailyNewTarget(active.getDailyNewCards());
        vo.setPaceStatus(detail.getPaceStatus());

        LocalDate today = LocalDate.now();
        int currentWeek = 1;
        List<RoadmapDetailVO.MilestoneVO> focusMilestones = new ArrayList<RoadmapDetailVO.MilestoneVO>();
        for (RoadmapDetailVO.MilestoneVO m : detail.getMilestones()) {
            if (!today.isBefore(m.getStartDate()) && !today.isAfter(m.getEndDate())) {
                currentWeek = m.getWeekIndex();
                focusMilestones.add(m);
            } else if (MilestoneStatus.BEHIND.getCode().equals(m.getStatus())) {
                focusMilestones.add(m);
            }
        }
        vo.setCurrentWeekIndex(currentWeek);

        fillTodayNewCards(vo, focusMilestones, dataSupport.loadLearnedCardIds(userId),
                active.getDailyNewCards() == null ? 20 : active.getDailyNewCards());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoadmapDetailVO replanActiveRoadmap(Long userId, RoadmapReplanDTO dto) {
        Preconditions.requireUser(userId);
        BizStudyRoadmap active = findActiveRoadmap(userId);
        if (active == null) {
            throw new BusinessException("当前没有进行中的备考路线图");
        }
        if (dto != null) {
            if (dto.getTargetExamDate() != null && !dto.getTargetExamDate().trim().isEmpty()) {
                LocalDate newDate = RoadmapAssembleSupport.parseExamDate(dto.getTargetExamDate());
                if (!newDate.isAfter(LocalDate.now())) {
                    throw new BusinessException("目标考试日期必须晚于今天");
                }
                active.setTargetExamDate(newDate);
            }
            if (dto.getDailyNewCards() != null) {
                active.setDailyNewCards(Math.max(5, Math.min(100, dto.getDailyNewCards())));
            }
            if (dto.getSprintReserveDays() != null) {
                active.setSprintReserveDays(Math.max(0, Math.min(60, dto.getSprintReserveDays())));
            }
        }

        List<Long> subjectIds = RoadmapAssembleSupport.readSubjectIds(objectMapper, active.getSubjectIdsJson());
        List<AdaptiveRoadmapPlanner.ChapterBucket> remaining = dataSupport.buildRemainingBuckets(userId, subjectIds);
        AdaptiveRoadmapPlanner.PlanOutput plan = AdaptiveRoadmapPlanner.buildPlan(
                LocalDate.now(), active.getTargetExamDate(), active.getSprintReserveDays(),
                active.getDailyNewCards(), remaining);

        milestoneMapper.delete(new LambdaQueryWrapper<BizRoadmapMilestone>()
                .eq(BizRoadmapMilestone::getRoadmapId, active.getRoadmapId())
                .ne(BizRoadmapMilestone::getStatus, MilestoneStatus.COMPLETED.getCode()));
        savePlannedMilestones(active.getRoadmapId(), plan.getMilestones());

        active.setTotalTargetCards(plan.getTotalTargetCards());
        active.setLastReplannedAt(LocalDateTime.now());
        roadmapMapper.updateById(active);
        return assembleDetail(userId, active, plan.isOverloaded(), plan.getSuggestedDailyNewCards());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoadmap(Long userId, Long roadmapId) {
        Preconditions.requireUser(userId);
        BizStudyRoadmap roadmap = roadmapMapper.selectById(roadmapId);
        if (roadmap == null || !userId.equals(roadmap.getUserId())) {
            throw new BusinessException("备考路线图不存在或无权操作");
        }
        milestoneMapper.delete(new LambdaQueryWrapper<BizRoadmapMilestone>()
                .eq(BizRoadmapMilestone::getRoadmapId, roadmapId));
        roadmapMapper.deleteById(roadmapId);
    }

    private void fillTodayNewCards(RoadmapTodayVO vo, List<RoadmapDetailVO.MilestoneVO> focusMilestones,
                                   Set<Long> learnedCardIds, int limit) {
        Set<Long> picked = new HashSet<Long>();
        for (RoadmapDetailVO.MilestoneVO m : focusMilestones) {
            if (vo.getNewCards().size() >= limit) {
                break;
            }
            List<BizCard> candidates = cardService.lambdaQuery()
                    .eq(BizCard::getSubjectId, m.getSubjectId())
                    .eq(m.getChapterId() != null, BizCard::getChapterId, m.getChapterId())
                    .isNull(m.getChapterId() == null, BizCard::getChapterId)
                    .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                    .orderByAsc(BizCard::getCardId)
                    .list();
            for (BizCard c : candidates) {
                if (vo.getNewCards().size() >= limit) {
                    break;
                }
                if (!learnedCardIds.contains(c.getCardId()) && picked.add(c.getCardId())) {
                    RoadmapTodayVO.TodayNewCardItem item = new RoadmapTodayVO.TodayNewCardItem();
                    item.setCardId(c.getCardId());
                    item.setSubjectId(c.getSubjectId());
                    item.setSubjectName(m.getSubjectName());
                    item.setChapterId(c.getChapterId());
                    item.setChapterName(m.getChapterName());
                    item.setFrontContent(c.getFrontContent());
                    item.setCardType(c.getCardType() == null ? "QA" : c.getCardType());
                    vo.getNewCards().add(item);
                }
            }
        }
    }

    private RoadmapDetailVO assembleDetail(Long userId, BizStudyRoadmap roadmap,
                                           Boolean overloadedOverride, Integer suggestedOverride) {
        List<Long> subjectIds = RoadmapAssembleSupport.readSubjectIds(objectMapper, roadmap.getSubjectIdsJson());
        Map<Long, String> subjectNames = dataSupport.loadSubjectNames(subjectIds);
        Set<Long> learnedCardIds = dataSupport.loadLearnedCardIds(userId);
        List<BizRoadmapMilestone> rows = milestoneMapper.selectList(
                new LambdaQueryWrapper<BizRoadmapMilestone>()
                        .eq(BizRoadmapMilestone::getRoadmapId, roadmap.getRoadmapId())
                        .orderByAsc(BizRoadmapMilestone::getWeekIndex)
                        .orderByAsc(BizRoadmapMilestone::getMilestoneId));
        Map<String, Integer> chapterLearnedMap = dataSupport.countLearnedBySubjectChapter(subjectIds, learnedCardIds);
        return RoadmapAssembleSupport.buildDetailVO(roadmap, subjectIds, rows, subjectNames,
                chapterLearnedMap, overloadedOverride, suggestedOverride);
    }

    private void savePlannedMilestones(Long roadmapId, List<AdaptiveRoadmapPlanner.PlannedMilestone> list) {
        for (AdaptiveRoadmapPlanner.PlannedMilestone pm : list) {
            BizRoadmapMilestone entity = new BizRoadmapMilestone();
            entity.setRoadmapId(roadmapId);
            entity.setWeekIndex(pm.getWeekIndex());
            entity.setStartDate(pm.getStartDate());
            entity.setEndDate(pm.getEndDate());
            entity.setSubjectId(pm.getSubjectId());
            entity.setChapterId(pm.getChapterId());
            entity.setChapterName(pm.getChapterName());
            entity.setTargetCards(pm.getTargetCards());
            entity.setCompletedCards(0);
            entity.setStatus(MilestoneStatus.PENDING.getCode());
            milestoneMapper.insert(entity);
        }
    }

    private BizStudyRoadmap findActiveRoadmap(Long userId) {
        List<BizStudyRoadmap> list = roadmapMapper.selectList(new LambdaQueryWrapper<BizStudyRoadmap>()
                .eq(BizStudyRoadmap::getUserId, userId)
                .eq(BizStudyRoadmap::getStatus, RoadmapStatus.ACTIVE.getCode())
                .orderByDesc(BizStudyRoadmap::getRoadmapId)
                .last("LIMIT 1"));
        return list.isEmpty() ? null : list.get(0);
    }
}
