package com.card.learn.module.learning.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.mapper.BizDeckSubscriptionMapper;
import com.card.learn.module.learning.mapper.BizUserDeckCardMapper;
import com.card.learn.module.learning.mapper.BizUserDeckMapper;
import com.card.learn.module.learning.model.entity.BizDeckSubscription;
import com.card.learn.module.learning.model.entity.BizUserDeck;
import com.card.learn.module.learning.model.entity.BizUserDeckCard;
import com.card.learn.module.learning.support.ShareCodeGenerator;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 卡组广场管理端治理控制器（v6.8，/admin/** 仅管理员可访问）
 */
@RestController
@RequestMapping("/admin/plaza")
@Api(tags = "卡组广场治理（管理端）")
@RequiredArgsConstructor
public class AdminDeckPlazaController {

    private final BizUserDeckMapper deckMapper;
    private final BizUserDeckCardMapper deckCardMapper;
    private final BizDeckSubscriptionMapper subscriptionMapper;
    private final ISysUserService sysUserService;
    private final SecurityUtils securityUtils;

    @GetMapping("/decks")
    @ApiOperation("查询全站卡组列表（支持公开/私密/科目/关键字筛选）")
    public Result<List<Map<String, Object>>> listDecks(
            @RequestParam(value = "isPublic", required = false) Integer isPublic,
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "keyword", required = false) String keyword) {
        LambdaQueryWrapper<BizUserDeck> qw = new LambdaQueryWrapper<BizUserDeck>();
        if (isPublic != null) {
            qw.eq(BizUserDeck::getIsPublic, isPublic == 1 ? 1 : 0);
        }
        if (subjectId != null) {
            qw.eq(BizUserDeck::getSubjectId, subjectId);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.like(BizUserDeck::getDeckName, keyword.trim());
        }
        qw.orderByDesc(BizUserDeck::getIsPublic)
                .orderByDesc(BizUserDeck::getSubscriberCount)
                .orderByDesc(BizUserDeck::getUpdateTime);
        List<BizUserDeck> decks = deckMapper.selectList(qw);
        Map<Long, String> userNameCache = new HashMap<Long, String>();
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>(decks.size());
        for (BizUserDeck d : decks) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("deckId", d.getDeckId());
            row.put("userId", d.getUserId());
            row.put("ownerName", resolveOwnerName(d.getUserId(), userNameCache));
            row.put("deckName", d.getDeckName());
            row.put("description", d.getDescription());
            row.put("subjectId", d.getSubjectId());
            row.put("coverTheme", d.getCoverTheme());
            row.put("isPublic", d.getIsPublic());
            row.put("shareCode", d.getShareCode());
            row.put("cloneCount", d.getCloneCount() == null ? 0 : d.getCloneCount());
            row.put("subscriberCount", d.getSubscriberCount() == null ? 0 : d.getSubscriberCount());
            row.put("ratingAvg", d.getRatingAvg() == null ? BigDecimal.ZERO : d.getRatingAvg());
            row.put("ratingCount", d.getRatingCount() == null ? 0 : d.getRatingCount());
            row.put("contentVersion", d.getContentVersion() == null ? 1 : d.getContentVersion());
            Long cardCnt = deckCardMapper.selectCount(new LambdaQueryWrapper<BizUserDeckCard>()
                    .eq(BizUserDeckCard::getDeckId, d.getDeckId()));
            row.put("cardCount", cardCnt == null ? 0L : cardCnt);
            row.put("createTime", d.getCreateTime());
            row.put("updateTime", d.getUpdateTime());
            result.add(row);
        }
        return Result.success(result);
    }

    @PostMapping("/decks/official")
    @ApiOperation("管理员创建官方精选公开卡组")
    @Transactional(rollbackFor = Exception.class)
    public Result<BizUserDeck> createOfficialDeck(@RequestBody Map<String, Object> body) {
        String name = body == null || body.get("deckName") == null ? "" : body.get("deckName").toString().trim();
        if (name.isEmpty()) {
            throw new BusinessException("卡组名称不能为空");
        }
        BizUserDeck deck = new BizUserDeck();
        deck.setUserId(securityUtils.getCurrentUserId());
        deck.setDeckName(name);
        deck.setDescription(body.get("description") == null ? "官方精选推荐卡组" : body.get("description").toString().trim());
        deck.setCoverTheme(body.get("coverTheme") == null || body.get("coverTheme").toString().trim().isEmpty()
                ? "official" : body.get("coverTheme").toString().trim());
        if (body.get("subjectId") != null && !body.get("subjectId").toString().trim().isEmpty()) {
            deck.setSubjectId(Long.valueOf(body.get("subjectId").toString()));
        }
        deck.setIsPublic(1);
        deck.setShareCode(ShareCodeGenerator.generate());
        deck.setCloneCount(0);
        deck.setSubscriberCount(0);
        deck.setRatingAvg(BigDecimal.ZERO);
        deck.setRatingCount(0);
        deck.setContentVersion(1);
        deck.setCreateTime(LocalDateTime.now());
        deck.setUpdateTime(LocalDateTime.now());
        deckMapper.insert(deck);
        return Result.success(deck);
    }

    @PutMapping("/decks/{deckId}")
    @ApiOperation("管理员编辑卡组信息")
    public Result<BizUserDeck> updateDeck(@PathVariable Long deckId, @RequestBody Map<String, Object> body) {
        BizUserDeck deck = deckMapper.selectById(deckId);
        if (deck == null) {
            throw new BusinessException("卡组不存在");
        }
        if (body != null) {
            if (body.get("deckName") != null && !body.get("deckName").toString().trim().isEmpty()) {
                deck.setDeckName(body.get("deckName").toString().trim());
            }
            if (body.get("description") != null) {
                deck.setDescription(body.get("description").toString().trim());
            }
            if (body.get("coverTheme") != null) {
                deck.setCoverTheme(body.get("coverTheme").toString().trim());
            }
            if (body.containsKey("subjectId")) {
                Object sv = body.get("subjectId");
                deck.setSubjectId(sv == null || sv.toString().trim().isEmpty() ? null : Long.valueOf(sv.toString()));
            }
            if (body.get("isPublic") != null) {
                int pub = Integer.parseInt(body.get("isPublic").toString()) == 1 ? 1 : 0;
                deck.setIsPublic(pub);
                if (pub == 1 && (deck.getShareCode() == null || deck.getShareCode().trim().isEmpty())) {
                    deck.setShareCode(ShareCodeGenerator.generate());
                }
            }
            deck.setUpdateTime(LocalDateTime.now());
            deckMapper.updateById(deck);
        }
        return Result.success(deck);
    }

    @PutMapping("/decks/{deckId}/visibility")
    @ApiOperation("管理员强制上架(公开)或下架(私密)卡组")
    public Result<Void> setVisibility(@PathVariable Long deckId, @RequestBody Map<String, Object> body) {
        BizUserDeck deck = deckMapper.selectById(deckId);
        if (deck == null) {
            throw new BusinessException("卡组不存在");
        }
        boolean pub = body != null && body.get("isPublic") != null
                && ("1".equals(body.get("isPublic").toString()) || "true".equalsIgnoreCase(body.get("isPublic").toString()));
        deck.setIsPublic(pub ? 1 : 0);
        if (pub && (deck.getShareCode() == null || deck.getShareCode().trim().isEmpty())) {
            deck.setShareCode(ShareCodeGenerator.generate());
        }
        deck.setUpdateTime(LocalDateTime.now());
        deckMapper.updateById(deck);
        return Result.success();
    }

    @DeleteMapping("/decks/{deckId}")
    @ApiOperation("管理员删除违规卡组")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> deleteDeck(@PathVariable Long deckId) {
        BizUserDeck deck = deckMapper.selectById(deckId);
        if (deck == null) {
            throw new BusinessException("卡组不存在");
        }
        subscriptionMapper.delete(new LambdaQueryWrapper<BizDeckSubscription>()
                .eq(BizDeckSubscription::getDeckId, deckId));
        deckMapper.deleteById(deckId);
        return Result.success();
    }

    private String resolveOwnerName(Long userId, Map<Long, String> cache) {
        if (userId == null) {
            return "未知用户";
        }
        if (cache.containsKey(userId)) {
            return cache.get(userId);
        }
        SysUser user = sysUserService.getById(userId);
        String name = (user != null && user.getNickname() != null && !user.getNickname().trim().isEmpty())
                ? user.getNickname()
                : (user != null && user.getUsername() != null ? user.getUsername() : "用户#" + userId);
        cache.put(userId, name);
        return name;
    }
}
