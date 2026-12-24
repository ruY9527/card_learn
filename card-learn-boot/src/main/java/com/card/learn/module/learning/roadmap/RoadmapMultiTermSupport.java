package com.card.learn.module.learning.roadmap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.constant.RoadmapStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.learning.mapper.BizRoadmapMilestoneMapper;
import com.card.learn.module.learning.mapper.BizStudyRoadmapMapper;
import com.card.learn.module.learning.model.entity.BizRoadmapMilestone;
import com.card.learn.module.learning.model.entity.BizStudyRoadmap;
import com.card.learn.module.learning.model.vo.IcsExportVO;
import com.card.learn.module.learning.model.vo.RoadmapDetailVO;
import com.card.learn.module.learning.model.vo.RoadmapListItemVO;
import com.card.learn.module.learning.service.IStudyRoadmapService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 多考期路线图列表、一键切换与 .ics 导出支撑组件（v3.2）
 * <p>
 * 独立承载新逻辑，避免 StudyRoadmapServiceImpl 超出 400 行架构红线。
 */
@Component
@RequiredArgsConstructor
public class RoadmapMultiTermSupport {

    private final BizStudyRoadmapMapper roadmapMapper;
    private final BizRoadmapMilestoneMapper milestoneMapper;
    private final IStudyRoadmapService roadmapService;

    /** 查询当前用户全部备考路线图（ACTIVE 优先，其次按创建时间倒序） */
    public List<RoadmapListItemVO> listRoadmaps(Long userId) {
        Preconditions.requireUser(userId);
        List<BizStudyRoadmap> rows = roadmapMapper.selectList(new LambdaQueryWrapper<BizStudyRoadmap>()
                .eq(BizStudyRoadmap::getUserId, userId)
                .orderByDesc(BizStudyRoadmap::getRoadmapId));
        rows.sort(Comparator.comparingInt((BizStudyRoadmap r) ->
                RoadmapStatus.ACTIVE.getCode().equals(r.getStatus()) ? 0 : 1));

        LocalDate today = LocalDate.now();
        List<RoadmapListItemVO> out = new ArrayList<RoadmapListItemVO>();
        for (BizStudyRoadmap r : rows) {
            List<BizRoadmapMilestone> milestones = milestoneMapper.selectList(
                    new LambdaQueryWrapper<BizRoadmapMilestone>()
                            .eq(BizRoadmapMilestone::getRoadmapId, r.getRoadmapId()));
            int target = 0;
            int completed = 0;
            for (BizRoadmapMilestone m : milestones) {
                target += m.getTargetCards() == null ? 0 : m.getTargetCards();
                completed += m.getCompletedCards() == null ? 0 : m.getCompletedCards();
            }
            RoadmapListItemVO vo = new RoadmapListItemVO();
            vo.setRoadmapId(r.getRoadmapId());
            vo.setTitle(r.getTitle());
            vo.setTargetExamDate(r.getTargetExamDate());
            vo.setDaysToExam(r.getTargetExamDate() == null ? 0L
                    : Math.max(0L, ChronoUnit.DAYS.between(today, r.getTargetExamDate())));
            vo.setStatus(r.getStatus());
            vo.setDailyNewCards(r.getDailyNewCards());
            vo.setSprintReserveDays(r.getSprintReserveDays());
            vo.setTotalTargetCards(target);
            vo.setTotalCompletedCards(completed);
            vo.setCompletionRatePercent(target == 0 ? 100.0
                    : Math.round((completed * 1000.0) / target) / 10.0);
            vo.setCreateTime(r.getCreateTime());
            out.add(vo);
        }
        return out;
    }

    /** 单事务切换活跃路线图：严格校验归属防 IDOR，旧 ACTIVE 置 PAUSED，目标置 ACTIVE */
    @Transactional(rollbackFor = Exception.class)
    public RoadmapDetailVO activateRoadmap(Long userId, Long roadmapId) {
        Preconditions.requireUser(userId);
        if (roadmapId == null) {
            throw new BusinessException("路线图ID不能为空");
        }
        BizStudyRoadmap target = roadmapMapper.selectById(roadmapId);
        if (target == null || !userId.equals(target.getUserId())) {
            throw new BusinessException("备考路线图不存在或无权操作");
        }
        if (RoadmapStatus.ACTIVE.getCode().equals(target.getStatus())) {
            return roadmapService.getActiveRoadmap(userId);
        }
        List<BizStudyRoadmap> oldActive = roadmapMapper.selectList(new LambdaQueryWrapper<BizStudyRoadmap>()
                .eq(BizStudyRoadmap::getUserId, userId)
                .eq(BizStudyRoadmap::getStatus, RoadmapStatus.ACTIVE.getCode()));
        for (BizStudyRoadmap old : oldActive) {
            old.setStatus(RoadmapStatus.PAUSED.getCode());
            roadmapMapper.updateById(old);
        }
        target.setStatus(RoadmapStatus.ACTIVE.getCode());
        roadmapMapper.updateById(target);
        return roadmapService.getActiveRoadmap(userId);
    }

    /** 导出当前活跃路线图的学习日历（RFC 5545 .ics） */
    public IcsExportVO exportIcs(Long userId) {
        Preconditions.requireUser(userId);
        RoadmapDetailVO active = roadmapService.getActiveRoadmap(userId);
        if (active == null) {
            throw new BusinessException("当前没有进行中的备考路线图，无法导出日历");
        }
        return IcsCalendarExporter.export(active.getTitle(), active.getTargetExamDate(),
                active.getSprintReserveDays() == null ? 0 : active.getSprintReserveDays(),
                active.getMilestones());
    }
}
