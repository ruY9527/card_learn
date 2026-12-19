package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.vo.PlazaDeckVO;
import com.card.learn.module.learning.service.IDeckPlazaService;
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
import java.util.Map;

/**
 * 共享卡组广场与订阅增量同步控制器（v2.1）
 */
@RestController
@RequestMapping("/learning/plaza")
@Api(tags = "共享卡组广场")
@RequiredArgsConstructor
public class DeckPlazaController {

    private final IDeckPlazaService deckPlazaService;
    private final SecurityUtils securityUtils;

    @GetMapping("/decks")
    @ApiOperation("查询公开卡组广场列表")
    public Result<List<PlazaDeckVO>> listPlazaDecks(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "sortBy", defaultValue = "hot") String sortBy) {
        return Result.success(deckPlazaService.listPlazaDecks(
                securityUtils.getCurrentUserId(), subjectId, keyword, sortBy));
    }

    @PostMapping("/decks/{deckId}/subscribe")
    @ApiOperation("订阅或取消订阅公开卡组")
    public Result<Map<String, Object>> toggleSubscribe(@PathVariable Long deckId) {
        return Result.success(deckPlazaService.toggleSubscribe(securityUtils.getCurrentUserId(), deckId));
    }

    @PostMapping("/decks/{deckId}/rate")
    @ApiOperation("为公开卡组评分(1-5)")
    public Result<PlazaDeckVO> rateDeck(
            @PathVariable Long deckId,
            @RequestBody Map<String, Integer> body) {
        Integer rating = body == null ? null : body.get("rating");
        return Result.success(deckPlazaService.rateDeck(securityUtils.getCurrentUserId(), deckId, rating));
    }

    @PostMapping("/decks/{deckId}/sync")
    @ApiOperation("增量同步已订阅卡组最新版本")
    public Result<Map<String, Object>> syncSubscription(@PathVariable Long deckId) {
        return Result.success(deckPlazaService.syncSubscription(securityUtils.getCurrentUserId(), deckId));
    }

    @GetMapping("/subscriptions")
    @ApiOperation("查询我的公开卡组订阅列表")
    public Result<List<PlazaDeckVO>> listSubscriptions() {
        return Result.success(deckPlazaService.listMySubscriptions(securityUtils.getCurrentUserId()));
    }
}
