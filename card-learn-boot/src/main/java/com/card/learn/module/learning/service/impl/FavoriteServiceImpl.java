package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.card.learn.module.learning.mapper.BizUserFavoriteMapper;
import com.card.learn.module.learning.model.dto.FavoriteToggleDTO;
import com.card.learn.module.learning.model.entity.BizUserFavorite;
import com.card.learn.module.learning.model.vo.FavoriteCardVO;
import com.card.learn.module.learning.model.vo.FavoriteCheckVO;
import com.card.learn.module.learning.model.vo.FavoriteExportVO;
import com.card.learn.module.learning.model.vo.FavoriteToggleVO;
import com.card.learn.module.learning.service.IFavoriteService;
import com.card.learn.module.learning.support.FavoriteMarkdownBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户收藏夹服务实现
 */
@Service
@RequiredArgsConstructor
public class FavoriteServiceImpl implements IFavoriteService {

    private static final int MAX_BATCH_CHECK = 200;
    private static final int MAX_REMARK_LENGTH = 200;

    private final BizUserFavoriteMapper favoriteMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FavoriteToggleVO toggle(Long userId, FavoriteToggleDTO dto) {
        requireUser(userId);
        if (dto == null || dto.getCardId() == null) {
            throw new BusinessException("卡片ID不能为空");
        }
        BizUserFavorite existing = favoriteMapper.selectOne(Wrappers.<BizUserFavorite>lambdaQuery()
                .eq(BizUserFavorite::getUserId, userId)
                .eq(BizUserFavorite::getCardId, dto.getCardId())
                .last("LIMIT 1"));
        FavoriteToggleVO vo = new FavoriteToggleVO();
        if (existing != null) {
            favoriteMapper.deleteById(existing.getId());
            vo.setFavorited(false);
        } else {
            BizUserFavorite favorite = new BizUserFavorite();
            favorite.setUserId(userId);
            favorite.setCardId(dto.getCardId());
            favorite.setRemark(dto.getRemark());
            favoriteMapper.insert(favorite);
            vo.setFavorited(true);
        }
        vo.setTotalCount(totalOf(userId));
        return vo;
    }

    @Override
    public List<FavoriteCheckVO> check(Long userId, String cardIds) {
        requireUser(userId);
        List<Long> ids = parseIds(cardIds);
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> favorited = new HashSet<Long>();
        for (BizUserFavorite favorite : favoriteMapper.selectList(Wrappers.<BizUserFavorite>lambdaQuery()
                .eq(BizUserFavorite::getUserId, userId)
                .in(BizUserFavorite::getCardId, ids))) {
            favorited.add(favorite.getCardId());
        }
        List<FavoriteCheckVO> result = new ArrayList<FavoriteCheckVO>();
        for (Long id : ids) {
            FavoriteCheckVO vo = new FavoriteCheckVO();
            vo.setCardId(id);
            vo.setFavorited(favorited.contains(id));
            result.add(vo);
        }
        return result;
    }

    @Override
    public Page<FavoriteCardVO> list(Long userId, Long subjectId, Integer pageNum, Integer pageSize) {
        requireUser(userId);
        Page<FavoriteCardVO> page = new Page<FavoriteCardVO>(pageNum == null ? 1 : pageNum,
                pageSize == null ? 20 : Math.min(pageSize, 200));
        Page<FavoriteCardVO> result = favoriteMapper.selectFavoritePage(page, userId, subjectId);
        if (result != null && result.getRecords() != null) {
            for (FavoriteCardVO vo : result.getRecords()) {
                vo.setClozeCount(ClozeSyntaxUtil.countBlanks(vo.getFrontContent()));
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRemark(Long userId, Long cardId, String remark) {
        Preconditions.requireUser(userId);
        if (cardId == null) {
            throw new BusinessException("卡片ID不能为空");
        }
        String clean = remark == null ? "" : remark.trim();
        if (clean.length() > MAX_REMARK_LENGTH) {
            throw new BusinessException("收藏备注不能超过 200 字符");
        }
        BizUserFavorite existing = favoriteMapper.selectOne(Wrappers.<BizUserFavorite>lambdaQuery()
                .eq(BizUserFavorite::getUserId, userId)
                .eq(BizUserFavorite::getCardId, cardId)
                .last("LIMIT 1"));
        if (existing == null) {
            throw new BusinessException("收藏记录不存在或无权修改");
        }
        existing.setRemark(clean);
        favoriteMapper.updateById(existing);
    }

    @Override
    public FavoriteExportVO exportMarkdown(Long userId, Long subjectId) {
        requireUser(userId);
        Page<FavoriteCardVO> page = new Page<FavoriteCardVO>(1, 500);
        Page<FavoriteCardVO> result = favoriteMapper.selectFavoritePage(page, userId, subjectId);
        List<FavoriteCardVO> records = (result == null || result.getRecords() == null)
                ? Collections.<FavoriteCardVO>emptyList()
                : result.getRecords();
        LocalDate today = LocalDate.now();
        FavoriteExportVO vo = new FavoriteExportVO();
        vo.setFileName("favorites-" + today.format(DateTimeFormatter.BASIC_ISO_DATE) + ".md");
        vo.setContent(FavoriteMarkdownBuilder.build(records, today));
        vo.setMimeType("text/markdown;charset=utf-8");
        vo.setCardCount(records.size());
        return vo;
    }

    private int totalOf(Long userId) {
        Long count = favoriteMapper.selectCount(Wrappers.<BizUserFavorite>lambdaQuery()
                .eq(BizUserFavorite::getUserId, userId));
        return count == null ? 0 : count.intValue();
    }

    private List<Long> parseIds(String cardIds) {
        if (cardIds == null || cardIds.trim().length() == 0) {
            return Collections.emptyList();
        }
        List<Long> result = new ArrayList<Long>();
        String[] parts = cardIds.split(",");
        for (String part : parts) {
            try {
                result.add(Long.valueOf(part.trim()));
            } catch (NumberFormatException ignored) {
                // 跳过非法 ID，避免单个脏参数导致整批查询失败
            }
            if (result.size() >= MAX_BATCH_CHECK) {
                break;
            }
        }
        return result;
    }

    private void requireUser(Long userId) {
        com.card.learn.common.util.Preconditions.requireUser(userId);
    }
}
