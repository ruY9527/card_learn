package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.MilestoneStatus;
import com.card.learn.common.constant.RoadmapStatus;
import com.card.learn.common.exception.BusinessException;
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
import com.card.learn.module.learning.roadmap.RoadmapDataSupport;
import com.card.learn.module.learning.service.IStudyRoadmapService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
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
        requireUser(userId);
        if (dto == null || dto.getSubjectIds() == null || dto.getSubjectIds().isEmpty()) {
            throw new BusinessException("请至少选择一个备考科目");
        }
        LocalDate examDate = parseExamDate(dto.getTargetExamDate());
        if (!examDate.isAfter(LocalDate.now())) {
            throw new BusinessException("目标考试日期必须晚于今天");
        }

        // 将旧活跃计划归档为 PAUSED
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
        roadmap.setSubjectIdsJson(writeSubjectIds(dto.getSubjectIds()));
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
        requireUser(userId);
        BizStudyRoadmap active = findActiveRoadmap(userId);
        if (active == null) {
            return null;
        }
        return assembleDetail(userId, active, null, null);
    }

    @Override
    public RoadmapTodayVO getTodayTasks(Long userId) {
        requireUser(userId);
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

        Set<Long> learnedCardIds = dataSupport.loadLearnedCardIds(userId);
        int limit = active.getDailyNewCards() == null ? 20 : active.getDailyNewCards();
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
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoadmapDetailVO replanActiveRoadmap(Long userId, RoadmapReplanDTO dto) {
        requireUser(userId);
        BizStudyRoadmap active = findActiveRoadmap(userId);
        if (active == null) {
            throw new BusinessException("当前没有进行中的备考路线图");
        }
        if (dto != null) {
            if (dto.getTargetExamDate() != null && !dto.getTargetExamDate().trim().isEmpty()) {
                LocalDate newDate = parseExamDate(dto.getTargetExamDate());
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

        List<Long> subjectIds = readSubjectIds(active.getSubjectIdsJson());
        List<AdaptiveRoadmapPlanner.ChapterBucket> remaining = dataSupport.buildRemainingBuckets(userId, subjectIds);
        AdaptiveRoadmapPlanner.PlanOutput plan = AdaptiveRoadmapPlanner.buildPlan(
                LocalDate.now(), active.getTargetExamDate(), active.getSprintReserveDays(),
                active.getDailyNewCards(), remaining);

        // 删除未完成里程碑并按剩余未学卡片重排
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
        requireUser(userId);
        BizStudyRoadmap roadmap = roadmapMapper.selectById(roadmapId);
        if (roadmap == null || !userId.equals(roadmap.getUserId())) {
            throw new BusinessException("备考路线图不存在或无权操作");
        }
        milestoneMapper.delete(new LambdaQueryWrapper<BizRoadmapMilestone>()
                .eq(BizRoadmapMilestone::getRoadmapId, roadmapId));
        roadmapMapper.deleteById(roadmapId);
    }

    private RoadmapDetailVO assembleDetail(Long userId, BizStudyRoadmap roadmap,
                                           Boolean overloadedOverride, Integer suggestedOverride) {
        List<Long> subjectIds = readSubjectIds(roadmap.getSubjectIdsJson());
        Map<Long, String> subjectNames = dataSupport.loadSubjectNames(subjectIds);
        Set<Long> learnedCardIds = dataSupport.loadLearnedCardIds(userId);

        List<BizRoadmapMilestone> rows = milestoneMapper.selectList(
                new LambdaQueryWrapper<BizRoadmapMilestone>()
                        .eq(BizRoadmapMilestone::getRoadmapId, roadmap.getRoadmapId())
                        .orderByAsc(BizRoadmapMilestone::getWeekIndex)
                        .orderByAsc(BizRoadmapMilestone::getMilestoneId));

        Map<String, Integer> chapterLearnedMap = dataSupport.countLearnedBySubjectChapter(subjectIds, learnedCardIds);
        LocalDate today = LocalDate.now();
        int totalTarget = 0;
        int totalCompleted = 0;
        int behindCards = 0;
        boolean anyBehind = false;

        RoadmapDetailVO vo = new RoadmapDetailVO();
        vo.setRoadmapId(roadmap.getRoadmapId());
        vo.setTitle(roadmap.getTitle());
        vo.setTargetExamDate(roadmap.getTargetExamDate());
        vo.setDaysToExam(Math.max(0L, ChronoUnit.DAYS.between(today, roadmap.getTargetExamDate())));
        vo.setSubjectIds(subjectIds);
        vo.setDailyNewCards(roadmap.getDailyNewCards());
        vo.setDailyMinutes(roadmap.getDailyMinutes());
        vo.setSprintReserveDays(roadmap.getSprintReserveDays());
        vo.setStatus(roadmap.getStatus());
        vo.setLastReplannedAt(roadmap.getLastReplannedAt());

        for (BizRoadmapMilestone m : rows) {
            String bucketKey = m.getSubjectId() + "::" + (m.getChapterId() == null ? "NONE" : m.getChapterId());
            int learnedInBucket = chapterLearnedMap.containsKey(bucketKey) ? chapterLearnedMap.get(bucketKey) : 0;
            int target = m.getTargetCards() == null ? 0 : m.getTargetCards();
            int completed = Math.min(target, Math.max(m.getCompletedCards() == null ? 0 : m.getCompletedCards(), learnedInBucket));
            MilestoneStatus ms = AdaptiveRoadmapPlanner.evaluateStatus(today, m.getStartDate(), m.getEndDate(), target, completed);
            if (ms == MilestoneStatus.BEHIND) {
                anyBehind = true;
                behindCards += Math.max(0, target - completed);
            }
            totalTarget += target;
            totalCompleted += completed;

            RoadmapDetailVO.MilestoneVO mvo = new RoadmapDetailVO.MilestoneVO();
            mvo.setMilestoneId(m.getMilestoneId());
            mvo.setWeekIndex(m.getWeekIndex());
            mvo.setStartDate(m.getStartDate());
            mvo.setEndDate(m.getEndDate());
            mvo.setSubjectId(m.getSubjectId());
            mvo.setSubjectName(subjectNames.get(m.getSubjectId()));
            mvo.setChapterId(m.getChapterId());
            mvo.setChapterName(m.getChapterName());
            mvo.setTargetCards(target);
            mvo.setCompletedCards(completed);
            mvo.setStatus(ms.getCode());
            vo.getMilestones().add(mvo);
        }

        vo.setTotalTargetCards(totalTarget);
        vo.setTotalCompletedCards(totalCompleted);
        vo.setCompletionRatePercent(totalTarget == 0 ? 100.0 : Math.round((totalCompleted * 1000.0) / totalTarget) / 10.0);
        vo.setBehindCards(behindCards);
        vo.setPaceStatus(totalTarget > 0 && totalCompleted >= totalTarget
                ? MilestoneStatus.COMPLETED.getCode()
                : (anyBehind ? MilestoneStatus.BEHIND.getCode() : MilestoneStatus.ON_TRACK.getCode()));

        int effectiveDays = (int) Math.max(7L, vo.getDaysToExam() - roadmap.getSprintReserveDays());
        int remainingTotal = Math.max(0, totalTarget - totalCompleted);
        vo.setOverloaded(overloadedOverride != null ? overloadedOverride : remainingTotal > roadmap.getDailyNewCards() * effectiveDays);
        vo.setSuggestedDailyNewCards(suggestedOverride != null ? suggestedOverride
                : Math.max(5, Math.min(100, (remainingTotal + effectiveDays - 1) / effectiveDays)));
        return vo;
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

    private LocalDate parseExamDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new BusinessException("请设置目标考试日期");
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            throw new BusinessException("考试日期格式应为 yyyy-MM-dd");
        }
    }

    private String writeSubjectIds(List<Long> ids) {
        try {
            return objectMapper.writeValueAsString(ids);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<Long> readSubjectIds(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
    }
}
