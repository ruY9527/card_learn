package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.mapper.BizCardResourceMapper;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.model.vo.CardResourceVO;
import com.card.learn.module.content.model.vo.UrlPreviewVO;
import com.card.learn.module.content.service.IBizCardResourceService;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.util.CardResourceUrlUtil;
import com.card.learn.module.content.util.SafeUrlFetcher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 卡片扩展资料服务实现（v6.7）
 */
@Service
@RequiredArgsConstructor
public class BizCardResourceServiceImpl extends ServiceImpl<BizCardResourceMapper, BizCardResource>
        implements IBizCardResourceService {

    private static final int MAX_RESOURCES_PER_CARD = 20;
    private static final int DEFAULT_MAX_LINK_CHECK = 100;

    private final IBizCardService cardService;
    private final SafeUrlFetcher safeUrlFetcher;

    @Override
    public List<CardResourceVO> listVisibleResources(Long cardId, Long userId, boolean isAdmin) {
        if (cardId == null) {
            return Collections.emptyList();
        }
        List<BizCardResource> entities = baseMapper.selectVisibleByCardId(cardId, userId);
        List<CardResourceVO> list = new ArrayList<CardResourceVO>();
        if (entities != null) {
            for (BizCardResource entity : entities) {
                list.add(toVO(entity, userId, isAdmin));
            }
        }
        return list;
    }

    @Override
    public Map<Long, List<BizCardResource>> mapPublicResourcesByCardIds(List<Long> cardIds) {
        Map<Long, List<BizCardResource>> map = new HashMap<Long, List<BizCardResource>>();
        if (cardIds == null || cardIds.isEmpty()) {
            return map;
        }
        List<BizCardResource> rows = baseMapper.selectPublicByCardIds(cardIds);
        if (rows != null) {
            for (BizCardResource row : rows) {
                List<BizCardResource> bucket = map.get(row.getCardId());
                if (bucket == null) {
                    bucket = new ArrayList<BizCardResource>();
                    map.put(row.getCardId(), bucket);
                }
                bucket.add(row);
            }
        }
        return map;
    }

    @Override
    public List<BizCardResource> listVisibleEntities(Long cardId, Long userId) {
        if (cardId == null) {
            return Collections.emptyList();
        }
        List<BizCardResource> rows = baseMapper.selectVisibleByCardId(cardId, userId);
        return rows == null ? Collections.<BizCardResource>emptyList() : rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CardResourceVO addResource(Long cardId, CardResourceDTO dto, Long userId, boolean isAdmin) {
        if (cardId == null || cardService.getById(cardId) == null) {
            throw new BusinessException(AppMessages.CARD_NOT_FOUND);
        }
        if (dto == null) {
            throw new BusinessException("扩展资料参数不能为空");
        }
        String normalizedUrl = CardResourceUrlUtil.validateAndNormalizeUrl(dto.getUrl());
        String scope = resolveScope(dto.getScope(), isAdmin);

        Long existingCount = this.lambdaQuery()
                .eq(BizCardResource::getCardId, cardId)
                .eq(BizCardResource::getScope, scope)
                .eq(CardResourceUrlUtil.SCOPE_PRIVATE.equals(scope), BizCardResource::getCreateBy, userId)
                .count();
        if (existingCount != null && existingCount >= MAX_RESOURCES_PER_CARD) {
            throw new BusinessException("单张卡片最多挂载 " + MAX_RESOURCES_PER_CARD + " 条同范围扩展资料");
        }

        String platform = (dto.getPlatform() != null && !dto.getPlatform().trim().isEmpty())
                ? dto.getPlatform().trim().toUpperCase(Locale.ROOT)
                : CardResourceUrlUtil.detectPlatform(normalizedUrl);
        String resourceType = CardResourceUrlUtil.normalizeResourceType(dto.getResourceType(), normalizedUrl, platform);
        Integer startSeconds = dto.getStartSeconds() != null
                ? sanitizeStartSeconds(dto.getStartSeconds())
                : CardResourceUrlUtil.extractStartSeconds(normalizedUrl);

        String title = dto.getTitle() == null ? "" : dto.getTitle().trim();
        String summary = dto.getExtractedSummary() == null ? "" : dto.getExtractedSummary().trim();
        String linkStatus = CardResourceUrlUtil.STATUS_UNKNOWN;
        LocalDateTime checkedAt = null;

        if (Boolean.TRUE.equals(dto.getAutoFetchSummary()) || title.isEmpty()) {
            SafeUrlFetcher.FetchResult fetched = safeUrlFetcher.fetchContent(normalizedUrl);
            if (title.isEmpty() && fetched.getTitle() != null && !fetched.getTitle().isEmpty()) {
                title = fetched.getTitle();
            }
            if (summary.isEmpty() && fetched.getExtractedSummary() != null && !fetched.getExtractedSummary().isEmpty()) {
                summary = fetched.getExtractedSummary();
            }
            if ("OK".equals(fetched.getStatus())) {
                linkStatus = CardResourceUrlUtil.STATUS_OK;
                checkedAt = LocalDateTime.now();
            } else if ("BROKEN".equals(fetched.getStatus())) {
                linkStatus = CardResourceUrlUtil.STATUS_BROKEN;
                checkedAt = LocalDateTime.now();
            }
        }
        if (title.isEmpty()) {
            title = platform + " 参考资料";
        }
        if (title.length() > 200) {
            title = title.substring(0, 200);
        }

        BizCardResource entity = new BizCardResource();
        entity.setCardId(cardId);
        entity.setResourceType(resourceType);
        entity.setTitle(title);
        entity.setUrl(normalizedUrl);
        entity.setPlatform(platform);
        entity.setStartSeconds(startSeconds);
        entity.setExtractedSummary(summary.isEmpty() ? null : summary);
        entity.setScope(scope);
        entity.setCreateBy(userId);
        entity.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        entity.setLinkStatus(linkStatus);
        entity.setLastCheckedAt(checkedAt);
        this.save(entity);

        return toVO(entity, userId, isAdmin);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CardResourceVO updateResource(Long resourceId, CardResourceDTO dto, Long userId, boolean isAdmin) {
        BizCardResource existing = requireEditableResource(resourceId, userId, isAdmin);
        if (dto == null) {
            throw new BusinessException("更新参数不能为空");
        }
        String normalizedUrl = CardResourceUrlUtil.validateAndNormalizeUrl(dto.getUrl());
        String platform = (dto.getPlatform() != null && !dto.getPlatform().trim().isEmpty())
                ? dto.getPlatform().trim().toUpperCase(Locale.ROOT)
                : CardResourceUrlUtil.detectPlatform(normalizedUrl);
        String resourceType = CardResourceUrlUtil.normalizeResourceType(dto.getResourceType(), normalizedUrl, platform);
        Integer startSeconds = dto.getStartSeconds() != null
                ? sanitizeStartSeconds(dto.getStartSeconds())
                : CardResourceUrlUtil.extractStartSeconds(normalizedUrl);

        existing.setUrl(normalizedUrl);
        existing.setPlatform(platform);
        existing.setResourceType(resourceType);
        existing.setStartSeconds(startSeconds);
        if (dto.getTitle() != null && !dto.getTitle().trim().isEmpty()) {
            String t = dto.getTitle().trim();
            existing.setTitle(t.length() > 200 ? t.substring(0, 200) : t);
        }
        if (dto.getExtractedSummary() != null) {
            String s = dto.getExtractedSummary().trim();
            existing.setExtractedSummary(s.isEmpty() ? null : s);
        }
        if (dto.getSortOrder() != null) {
            existing.setSortOrder(dto.getSortOrder());
        }
        if (isAdmin && dto.getScope() != null && !dto.getScope().trim().isEmpty()) {
            existing.setScope(resolveScope(dto.getScope(), true));
        }
        this.updateById(existing);
        return toVO(existing, userId, isAdmin);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteResource(Long resourceId, Long userId, boolean isAdmin) {
        BizCardResource existing = requireEditableResource(resourceId, userId, isAdmin);
        this.removeById(existing.getResourceId());
    }

    @Override
    public UrlPreviewVO previewUrl(String url) {
        SafeUrlFetcher.FetchResult fetched = safeUrlFetcher.fetchContent(url);
        UrlPreviewVO vo = new UrlPreviewVO();
        vo.setUrl(fetched.getUrl());
        vo.setPlatform(fetched.getPlatform());
        vo.setResourceType(fetched.getResourceType());
        vo.setStartSeconds(fetched.getStartSeconds());
        vo.setTitle(fetched.getTitle());
        vo.setExtractedSummary(fetched.getExtractedSummary());
        vo.setJumpUrl(CardResourceUrlUtil.buildJumpUrl(fetched.getUrl(), fetched.getPlatform(), fetched.getStartSeconds()));
        vo.setEmbedUrl(CardResourceUrlUtil.buildEmbedUrl(fetched.getUrl(), fetched.getPlatform(), fetched.getStartSeconds()));
        vo.setFetchStatus(fetched.getStatus());
        vo.setFetchMessage(fetched.getMessage());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CardResourceVO refreshSummary(Long resourceId, Long userId, boolean isAdmin) {
        BizCardResource existing = requireEditableResource(resourceId, userId, isAdmin);
        SafeUrlFetcher.FetchResult fetched = safeUrlFetcher.fetchContent(existing.getUrl());
        if (fetched.getExtractedSummary() != null && !fetched.getExtractedSummary().isEmpty()) {
            existing.setExtractedSummary(fetched.getExtractedSummary());
        }
        if ((existing.getTitle() == null || existing.getTitle().trim().isEmpty())
                && fetched.getTitle() != null && !fetched.getTitle().isEmpty()) {
            existing.setTitle(fetched.getTitle());
        }
        if ("OK".equals(fetched.getStatus())) {
            existing.setLinkStatus(CardResourceUrlUtil.STATUS_OK);
        } else if ("BROKEN".equals(fetched.getStatus())) {
            existing.setLinkStatus(CardResourceUrlUtil.STATUS_BROKEN);
        }
        existing.setLastCheckedAt(LocalDateTime.now());
        this.updateById(existing);
        return toVO(existing, userId, isAdmin);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void attachResourcesBatch(Long cardId, List<CardResourceDTO> resources, Long operatorId) {
        if (cardId == null || resources == null || resources.isEmpty()) {
            return;
        }
        Set<String> existingUrls = new HashSet<String>();
        List<BizCardResource> existing = this.lambdaQuery()
                .eq(BizCardResource::getCardId, cardId)
                .list();
        for (BizCardResource r : existing) {
            if (r.getUrl() != null) {
                existingUrls.add(r.getUrl().trim());
            }
        }
        int order = existing.size();
        for (CardResourceDTO dto : resources) {
            if (dto == null || dto.getUrl() == null || dto.getUrl().trim().isEmpty()) {
                continue;
            }
            String normalizedUrl;
            try {
                normalizedUrl = CardResourceUrlUtil.validateAndNormalizeUrl(dto.getUrl());
            } catch (BusinessException ignored) {
                continue;
            }
            if (!existingUrls.add(normalizedUrl)) {
                continue;
            }
            String platform = (dto.getPlatform() != null && !dto.getPlatform().trim().isEmpty())
                    ? dto.getPlatform().trim().toUpperCase(Locale.ROOT)
                    : CardResourceUrlUtil.detectPlatform(normalizedUrl);
            String type = CardResourceUrlUtil.normalizeResourceType(dto.getResourceType(), normalizedUrl, platform);
            Integer startSeconds = dto.getStartSeconds() != null
                    ? sanitizeStartSeconds(dto.getStartSeconds())
                    : CardResourceUrlUtil.extractStartSeconds(normalizedUrl);

            BizCardResource entity = new BizCardResource();
            entity.setCardId(cardId);
            entity.setResourceType(type);
            String title = (dto.getTitle() == null || dto.getTitle().trim().isEmpty())
                    ? platform + " 参考资料" : dto.getTitle().trim();
            entity.setTitle(title.length() > 200 ? title.substring(0, 200) : title);
            entity.setUrl(normalizedUrl);
            entity.setPlatform(platform);
            entity.setStartSeconds(startSeconds);
            entity.setExtractedSummary(dto.getExtractedSummary() == null || dto.getExtractedSummary().trim().isEmpty()
                    ? null : dto.getExtractedSummary().trim());
            entity.setScope(CardResourceUrlUtil.SCOPE_PUBLIC);
            entity.setCreateBy(operatorId);
            entity.setSortOrder(dto.getSortOrder() == null ? order++ : dto.getSortOrder());
            entity.setLinkStatus(CardResourceUrlUtil.STATUS_UNKNOWN);
            this.save(entity);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void migrateResourcesToCard(Long keepCardId, List<Long> removeCardIds) {
        if (keepCardId == null || removeCardIds == null || removeCardIds.isEmpty()) {
            return;
        }
        Set<String> keepUrls = new HashSet<String>();
        List<BizCardResource> keepRows = this.lambdaQuery()
                .eq(BizCardResource::getCardId, keepCardId)
                .list();
        for (BizCardResource r : keepRows) {
            if (r.getUrl() != null) {
                keepUrls.add(r.getUrl().trim());
            }
        }
        List<BizCardResource> removeRows = this.lambdaQuery()
                .in(BizCardResource::getCardId, removeCardIds)
                .list();
        for (BizCardResource r : removeRows) {
            String urlKey = r.getUrl() == null ? "" : r.getUrl().trim();
            if (!urlKey.isEmpty() && keepUrls.add(urlKey)) {
                r.setCardId(keepCardId);
                this.updateById(r);
            } else {
                this.removeById(r.getResourceId());
            }
        }
    }

    @Override
    public List<BizCardResource> listBrokenResourcesByCardIds(List<Long> cardIds) {
        if (cardIds == null || cardIds.isEmpty()) {
            return Collections.emptyList();
        }
        return this.list(new LambdaQueryWrapper<BizCardResource>()
                .in(BizCardResource::getCardId, cardIds)
                .eq(BizCardResource::getLinkStatus, CardResourceUrlUtil.STATUS_BROKEN));
    }

    @Override
    public Map<String, Object> checkLinksForCardIds(List<Long> cardIds, int maxCheckCount) {
        int limit = maxCheckCount <= 0 ? DEFAULT_MAX_LINK_CHECK : Math.min(maxCheckCount, 200);
        List<BizCardResource> targets;
        if (cardIds == null || cardIds.isEmpty()) {
            targets = this.lambdaQuery()
                    .orderByAsc(BizCardResource::getLastCheckedAt)
                    .last("LIMIT " + limit)
                    .list();
        } else {
            targets = this.lambdaQuery()
                    .in(BizCardResource::getCardId, cardIds)
                    .orderByAsc(BizCardResource::getLastCheckedAt)
                    .last("LIMIT " + limit)
                    .list();
        }

        int checked = 0;
        int okCount = 0;
        int brokenCount = 0;
        int unknownCount = 0;
        List<Map<String, Object>> brokenItems = new ArrayList<Map<String, Object>>();

        for (BizCardResource r : targets) {
            SafeUrlFetcher.LinkCheckResult res = safeUrlFetcher.checkLink(r.getUrl());
            r.setLinkStatus(res.getLinkStatus());
            r.setLastCheckedAt(LocalDateTime.now());
            this.updateById(r);
            checked++;
            if (CardResourceUrlUtil.STATUS_OK.equals(res.getLinkStatus())) {
                okCount++;
            } else if (CardResourceUrlUtil.STATUS_BROKEN.equals(res.getLinkStatus())) {
                brokenCount++;
                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("resourceId", r.getResourceId());
                item.put("cardId", r.getCardId());
                item.put("title", r.getTitle());
                item.put("url", r.getUrl());
                item.put("platform", r.getPlatform());
                item.put("reason", res.getMessage());
                brokenItems.add(item);
            } else {
                unknownCount++;
            }
        }

        Map<String, Object> report = new LinkedHashMap<String, Object>();
        report.put("checkedCount", checked);
        report.put("okCount", okCount);
        report.put("brokenCount", brokenCount);
        report.put("unknownCount", unknownCount);
        report.put("brokenItems", brokenItems);
        return report;
    }

    private BizCardResource requireEditableResource(Long resourceId, Long userId, boolean isAdmin) {
        if (resourceId == null) {
            throw new BusinessException("资料ID不能为空");
        }
        BizCardResource existing = this.getById(resourceId);
        if (existing == null) {
            throw new BusinessException("扩展资料不存在");
        }
        if (CardResourceUrlUtil.SCOPE_PUBLIC.equals(existing.getScope())) {
            if (!isAdmin) {
                throw new BusinessException("仅管理员可修改公共扩展资料");
            }
        } else {
            if (!isAdmin && (userId == null || !userId.equals(existing.getCreateBy()))) {
                throw new BusinessException("无权修改他人的个人资料链接");
            }
        }
        return existing;
    }

    private String resolveScope(String rawScope, boolean isAdmin) {
        if (!isAdmin) {
            return CardResourceUrlUtil.SCOPE_PRIVATE;
        }
        if (CardResourceUrlUtil.SCOPE_PRIVATE.equalsIgnoreCase(rawScope)) {
            return CardResourceUrlUtil.SCOPE_PRIVATE;
        }
        return CardResourceUrlUtil.SCOPE_PUBLIC;
    }

    private Integer sanitizeStartSeconds(Integer startSeconds) {
        if (startSeconds == null || startSeconds <= 0) {
            return null;
        }
        return Math.min(startSeconds, 86400);
    }

    private CardResourceVO toVO(BizCardResource entity, Long userId, boolean isAdmin) {
        CardResourceVO vo = new CardResourceVO();
        vo.setResourceId(entity.getResourceId());
        vo.setCardId(entity.getCardId());
        vo.setResourceType(entity.getResourceType());
        vo.setTitle(entity.getTitle());
        vo.setUrl(entity.getUrl());
        vo.setPlatform(entity.getPlatform());
        vo.setStartSeconds(entity.getStartSeconds());
        vo.setJumpUrl(CardResourceUrlUtil.buildJumpUrl(entity.getUrl(), entity.getPlatform(), entity.getStartSeconds()));
        vo.setEmbedUrl(CardResourceUrlUtil.buildEmbedUrl(entity.getUrl(), entity.getPlatform(), entity.getStartSeconds()));
        vo.setExtractedSummary(entity.getExtractedSummary());
        vo.setScope(entity.getScope());
        vo.setCreateBy(entity.getCreateBy());
        vo.setSortOrder(entity.getSortOrder());
        vo.setLinkStatus(entity.getLinkStatus());
        vo.setLastCheckedAt(entity.getLastCheckedAt());
        vo.setCreateTime(entity.getCreateTime());
        boolean editable = isAdmin
                || (CardResourceUrlUtil.SCOPE_PRIVATE.equals(entity.getScope())
                && userId != null && userId.equals(entity.getCreateBy()));
        vo.setEditable(editable);
        return vo;
    }
}
