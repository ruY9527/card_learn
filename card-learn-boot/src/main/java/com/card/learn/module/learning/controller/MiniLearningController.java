package com.card.learn.module.learning.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.learning.model.dto.CardStudyHistoryQueryDTO;
import com.card.learn.module.content.model.dto.MiniCardDTO;
import com.card.learn.module.learning.model.dto.MiniProgressDTO;
import com.card.learn.module.learning.model.dto.StudiedCardQueryDTO;
import com.card.learn.module.learning.service.MiniLearningService;
import com.card.learn.module.learning.model.vo.CardStudyHistoryVO;
import com.card.learn.module.learning.model.vo.StudiedCardVO;
import com.card.learn.module.learning.model.vo.SubjectStatsVO;
import com.card.learn.module.learning.model.vo.UserStatsVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序学习控制器（进度、统计、复习与学习历史）
 */
@RestController
@RequestMapping("/miniprogram")
@Api(tags = "小程序公开接口")
@RequiredArgsConstructor
public class MiniLearningController {

    private final MiniLearningService miniLearningService;

    /**
     * 获取科目学习统计
     */
    @GetMapping("/subjects/{subjectId}/stats")
    @ApiOperation("获取科目学习统计")
    public Result<SubjectStatsVO> getSubjectStats(
            @PathVariable Long subjectId,
            @RequestParam(required = false) String userId) {
        return Result.success(miniLearningService.getSubjectStats(subjectId, userId));
    }

    /**
     * 更新学习进度
     */
    @PostMapping("/progress")
    @ApiOperation("更新学习进度")
    public Result<Void> updateProgress(@RequestBody MiniProgressDTO dto) {
        miniLearningService.updateProgress(dto);
        return Result.success();
    }

    /**
     * 获取学习统计
     */
    @GetMapping("/stats")
    @ApiOperation("获取学习统计")
    public Result<UserStatsVO> getStats(@RequestParam(required = false) Long userId) {
        return Result.success(miniLearningService.getUserStats(userId));
    }

    /**
     * 获取待复习卡片
     */
    @GetMapping("/review")
    @ApiOperation("获取待复习卡片")
    public Result<List<MiniCardDTO>> getReviewCards(@RequestParam(required = false) Long userId) {
        return Result.success(miniLearningService.listReviewCards(userId));
    }

    /**
     * 获取用户学习过的卡片列表（分页）
     */
    @GetMapping("/study-history/cards")
    @ApiOperation("获取用户学习过的卡片列表")
    public Result<Page<StudiedCardVO>> getStudiedCards(StudiedCardQueryDTO queryDTO) {
        return Result.success(miniLearningService.pageStudiedCards(queryDTO));
    }

    /**
     * 获取某张卡片的学习历史记录
     */
    @GetMapping("/study-history/card/{cardId}")
    @ApiOperation("获取卡片学习历史记录")
    public Result<CardStudyHistoryVO> getCardStudyHistory(
            @PathVariable Long cardId,
            CardStudyHistoryQueryDTO queryDTO) {
        return Result.success(miniLearningService.getCardStudyHistory(cardId, queryDTO));
    }
}
