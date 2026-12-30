package com.card.learn.module.learning.sprint;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.learning.algorithm.FsrsAlgorithm;
import com.card.learn.module.learning.algorithm.MemorySchedulerDispatcher;
import com.card.learn.module.learning.algorithm.Sm2ToFsrsMigrator;
import com.card.learn.module.learning.mapper.BizUserProgressMapper;
import com.card.learn.module.learning.model.entity.BizUserProgress;
import com.card.learn.module.system.model.dto.LearnPlatformConfigDTO;
import com.card.learn.module.system.service.ILearnPlatformConfigService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 考前高危遗忘风险报告与速查讲义服务（v2.3）
 */
@Service
@RequiredArgsConstructor
public class SprintRiskService {

    private final BizUserProgressMapper progressMapper;
    private final IBizCardService cardService;

    private ILearnPlatformConfigService platformConfigService;

    @Autowired(required = false)
    public void setPlatformConfigService(ILearnPlatformConfigService platformConfigService) {
        this.platformConfigService = platformConfigService;
    }

    private LearnPlatformConfigDTO.SprintRiskRule riskRule() {
        return (platformConfigService != null && platformConfigService.getConfig() != null)
                ? platformConfigService.getConfig().getSprintRisk() : null;
    }

    public Map<String, Object> buildRiskReport(Long userId, Long subjectId, Integer topK) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        LearnPlatformConfigDTO.SprintRiskRule rule = riskRule();
        int defaultLimit = rule != null ? rule.getDefaultTopK() : 20;
        int limit = topK == null ? defaultLimit : Math.max(1, Math.min(100, topK));
        List<ExamRiskPredictor.RiskCardItem> items = computeRankedItems(userId, subjectId, limit, rule);
        int highCount = 0;
        int mediumCount = 0;
        for (ExamRiskPredictor.RiskCardItem item : items) {
            if ("HIGH".equals(item.getRiskLevel())) {
                highCount++;
            } else if ("MEDIUM".equals(item.getRiskLevel())) {
                mediumCount++;
            }
        }
        Map<String, Object> resp = new HashMap<String, Object>();
        resp.put("totalReturned", items.size());
        resp.put("highRiskCount", highCount);
        resp.put("mediumRiskCount", mediumCount);
        resp.put("items", items);
        return resp;
    }

    public String exportCheatSheet(Long userId, Long subjectId, Integer topK) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        LearnPlatformConfigDTO.SprintRiskRule rule = riskRule();
        int defaultLimit = rule != null ? rule.getCheatSheetTopK() : 30;
        int limit = topK == null ? defaultLimit : Math.max(1, Math.min(100, topK));
        List<ExamRiskPredictor.RiskCardItem> items = computeRankedItems(userId, subjectId, limit, rule);
        String title = subjectId == null ? "考前全科高危考点速查讲义" : "考前科目 #" + subjectId + " 速查讲义";
        return ExamRiskPredictor.buildCheatSheetMarkdown(title, items);
    }

    private List<ExamRiskPredictor.RiskCardItem> computeRankedItems(
            Long userId, Long subjectId, int limit, LearnPlatformConfigDTO.SprintRiskRule rule) {
        List<BizUserProgress> progresses = progressMapper.selectList(
                new LambdaQueryWrapper<BizUserProgress>().eq(BizUserProgress::getUserId, userId));
        if (progresses == null || progresses.isEmpty()) {
            return new ArrayList<ExamRiskPredictor.RiskCardItem>();
        }
        LocalDateTime now = LocalDateTime.now();
        List<ExamRiskPredictor.RiskCardItem> items = new ArrayList<ExamRiskPredictor.RiskCardItem>();
        for (BizUserProgress p : progresses) {
            BizCard card = cardService.getById(p.getCardId());
            if (card == null) {
                continue;
            }
            if (subjectId != null && !subjectId.equals(card.getSubjectId())) {
                continue;
            }
            BizUserProgress temp = Sm2ToFsrsMigrator.snapshotWithFsrs(p);

            double stability = temp.getFsrsStability() == null ? 1.0 : temp.getFsrsStability();
            double elapsed = MemorySchedulerDispatcher.computeElapsedDays(temp, now);
            int failStreak = p.getFailStreak() == null ? 0 : p.getFailStreak();
            int diff = card.getDifficultyLevel() == null ? 3 : card.getDifficultyLevel();
            int score = ExamRiskPredictor.computeRiskScore(elapsed, stability, failStreak, diff);
            double r = FsrsAlgorithm.retrievability(elapsed, stability);

            ExamRiskPredictor.RiskCardItem item = new ExamRiskPredictor.RiskCardItem();
            item.setCardId(card.getCardId());
            item.setSubjectId(card.getSubjectId());
            item.setFrontContent(card.getFrontContent());
            item.setBackContent(card.getBackContent());
            item.setRiskScore(score);
            if (rule != null) {
                if (score >= rule.getHighRiskThreshold()) {
                    item.setRiskLevel("HIGH");
                } else if (score >= rule.getMediumRiskThreshold()) {
                    item.setRiskLevel("MEDIUM");
                } else {
                    item.setRiskLevel("LOW");
                }
            } else {
                item.setRiskLevel(ExamRiskPredictor.toRiskLevel(score));
            }
            item.setRetrievabilityPercent(Math.round(r * 1000.0) / 10.0);
            item.setFailStreak(failStreak);
            items.add(item);
        }
        items.sort(new Comparator<ExamRiskPredictor.RiskCardItem>() {
            @Override
            public int compare(ExamRiskPredictor.RiskCardItem a, ExamRiskPredictor.RiskCardItem b) {
                return Integer.compare(b.getRiskScore(), a.getRiskScore());
            }
        });
        return items.size() > limit ? new ArrayList<ExamRiskPredictor.RiskCardItem>(items.subList(0, limit)) : items;
    }
}
