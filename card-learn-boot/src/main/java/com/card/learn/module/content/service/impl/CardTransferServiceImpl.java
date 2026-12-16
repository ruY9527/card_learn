package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.DuplicateStrategy;
import com.card.learn.common.constant.TransferFormat;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.mapper.BizCardTagMapper;
import com.card.learn.module.content.mapper.BizChapterMapper;
import com.card.learn.module.content.mapper.BizSubjectMapper;
import com.card.learn.module.content.mapper.BizTagMapper;
import com.card.learn.module.content.mapper.BizTransferLogMapper;
import com.card.learn.module.content.model.dto.ImportCommitDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizCardTag;
import com.card.learn.module.content.model.entity.BizChapter;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.entity.BizTag;
import com.card.learn.module.content.model.entity.BizTransferLog;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportPreviewVO;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.TransferLogVO;
import com.card.learn.module.content.service.IBizCardService;
import com.card.learn.module.content.service.ICardTransferService;
import com.card.learn.module.content.transfer.CardBatchImportSupport;
import com.card.learn.module.content.transfer.CardFileExporter;
import com.card.learn.module.content.transfer.CardFileParser;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import com.card.learn.module.learning.service.IUserDeckService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 多格式批量导入导出服务实现（v1.7 Phase 3）
 */
@Service
@RequiredArgsConstructor
public class CardTransferServiceImpl implements ICardTransferService {

    private static final String PREVIEW_KEY_PREFIX = "transfer:preview:";
    private static final String DECK_EXPORT_LIMIT_PREFIX = "transfer:deck_export:";
    private static final int DECK_DAILY_EXPORT_LIMIT = 10;
    private static final int MAX_PREVIEW_ITEMS = 50;

    private final CardFileParser fileParser;
    private final CardFileExporter fileExporter;
    private final CardBatchImportSupport batchImportSupport;
    private final IBizCardService cardService;
    private final BizSubjectMapper subjectMapper;
    private final BizChapterMapper chapterMapper;
    private final BizCardTagMapper cardTagMapper;
    private final BizTagMapper tagMapper;
    private final BizTransferLogMapper transferLogMapper;
    private final IUserDeckService userDeckService;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @Data
    public static class CachedPreviewPayload {
        private Long subjectId;
        private String fileName;
        private String detectedFormat;
        private List<ImportCardItem> items;
    }

    @Override
    public ImportPreviewVO previewImport(MultipartFile file, Long subjectId, String format, Long operatorId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传要导入的文件");
        }
        if (subjectId == null || subjectMapper.selectById(subjectId) == null) {
            throw new BusinessException("目标科目不存在");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("读取上传文件失败: " + e.getMessage());
        }

        TransferFormat requested = TransferFormat.fromCode(format);
        if (requested == null || requested == TransferFormat.ZIP) {
            throw new BusinessException("导入仅支持 AUTO / JSON / MARKDOWN / ANKI_TSV 格式");
        }
        String fileName = file.getOriginalFilename() == null ? "import.txt" : file.getOriginalFilename().trim();
        CardFileParser.ParseResult parsed = fileParser.parse(bytes, fileName, requested);
        int dupCount = batchImportSupport.markDuplicates(subjectId, parsed.getItems());

        String token = UUID.randomUUID().toString().replace("-", "");
        CachedPreviewPayload payload = new CachedPreviewPayload();
        payload.setSubjectId(subjectId);
        payload.setFileName(fileName);
        payload.setDetectedFormat(parsed.getDetectedFormat().getCode());
        payload.setItems(parsed.getItems());
        try {
            stringRedisTemplate.opsForValue().set(
                    PREVIEW_KEY_PREFIX + token,
                    objectMapper.writeValueAsString(payload),
                    30, TimeUnit.MINUTES);
        } catch (Exception e) {
            throw new BusinessException("缓存导入预演数据失败: " + e.getMessage());
        }

        ImportPreviewVO vo = new ImportPreviewVO();
        vo.setPreviewToken(token);
        vo.setDetectedFormat(parsed.getDetectedFormat().getCode());
        vo.setFileName(fileName);
        vo.setSubjectId(subjectId);
        vo.setTotalCount(parsed.getItems().size());
        vo.setDuplicateCount(dupCount);
        vo.setErrorCount(parsed.getErrors().size());
        vo.setErrors(parsed.getErrors());
        int limit = Math.min(MAX_PREVIEW_ITEMS, parsed.getItems().size());
        vo.setPreviewItems(new ArrayList<ImportCardItem>(parsed.getItems().subList(0, limit)));
        return vo;
    }

    @Override
    public ImportSummaryVO commitImport(ImportCommitDTO dto, Long operatorId) {
        if (dto == null || dto.getPreviewToken() == null || dto.getPreviewToken().trim().isEmpty()) {
            throw new BusinessException("previewToken 不能为空，请先执行导入预演");
        }
        String key = PREVIEW_KEY_PREFIX + dto.getPreviewToken().trim();
        String json = stringRedisTemplate.opsForValue().get(key);
        if (json == null || json.isEmpty()) {
            throw new BusinessException("导入预演已过期或不存在，请重新上传文件");
        }
        CachedPreviewPayload payload;
        try {
            payload = objectMapper.readValue(json, CachedPreviewPayload.class);
        } catch (IOException e) {
            throw new BusinessException("解析预演缓存失败");
        }

        ImportSummaryVO summary = batchImportSupport.commitBatch(
                payload.getSubjectId(),
                payload.getItems(),
                dto.getTarget(),
                DuplicateStrategy.fromCode(dto.getDuplicateStrategy()),
                !Boolean.FALSE.equals(dto.getAutoCreateChapter()),
                operatorId);

        stringRedisTemplate.delete(key);
        saveTransferLog(operatorId, "IMPORT", payload.getDetectedFormat(), "SUBJECT",
                payload.getSubjectId(), payload.getFileName(), summary);
        return summary;
    }

    @Override
    public CardFileExporter.ExportPayload exportAdminCards(Long subjectId, Long chapterId, Long tagId,
                                                           String format, Long operatorId) {
        TransferFormat targetFormat = TransferFormat.fromCode(format);
        if (targetFormat == null || targetFormat == TransferFormat.AUTO) {
            targetFormat = TransferFormat.JSON;
        }

        List<BizCard> cards = queryCardsForExport(subjectId, chapterId, tagId);
        List<ImportCardItem> items = convertCardsToItems(cards);
        String title = resolveExportTitle(subjectId, chapterId);
        CardFileExporter.ExportPayload payload = fileExporter.export(title, items, targetFormat);

        ImportSummaryVO summary = new ImportSummaryVO();
        summary.setTotal(items.size());
        String scopeType = chapterId != null ? "CHAPTER" : (subjectId != null ? "SUBJECT" : "BATCH");
        Long scopeId = chapterId != null ? chapterId : subjectId;
        saveTransferLog(operatorId, "EXPORT", targetFormat.getCode(), scopeType, scopeId, payload.getFileName(), summary);
        return payload;
    }

    @Override
    public CardFileExporter.ExportPayload exportUserDeck(Long userId, Long deckId, String format) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        checkDeckExportQuota(userId);

        TransferFormat targetFormat = TransferFormat.fromCode(format);
        if (targetFormat == null || targetFormat == TransferFormat.AUTO) {
            targetFormat = TransferFormat.MARKDOWN;
        }

        // 复用 IUserDeckService 校验卡组归属并获取有效卡片
        List<DeckCardVO> deckCards = userDeckService.listCards(userId, deckId);
        String deckTitle = "my_deck_" + deckId;
        List<UserDeckVO> myDecks = userDeckService.list(userId);
        for (UserDeckVO d : myDecks) {
            if (deckId.equals(d.getDeckId())) {
                deckTitle = d.getDeckName();
                break;
            }
        }

        List<Long> cardIds = new ArrayList<Long>();
        for (DeckCardVO dc : deckCards) {
            if (dc.getCardId() != null) {
                cardIds.add(dc.getCardId());
            }
        }
        List<BizCard> cards = cardIds.isEmpty()
                ? Collections.<BizCard>emptyList()
                : cardService.lambdaQuery()
                .in(BizCard::getCardId, cardIds)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .list();

        List<ImportCardItem> items = convertCardsToItems(cards);
        CardFileExporter.ExportPayload payload = fileExporter.export(deckTitle, items, targetFormat);

        ImportSummaryVO summary = new ImportSummaryVO();
        summary.setTotal(items.size());
        saveTransferLog(userId, "EXPORT", targetFormat.getCode(), "DECK", deckId, payload.getFileName(), summary);
        return payload;
    }

    @Override
    public PageResultVO<TransferLogVO> pageTransferLogs(int pageNum, int pageSize, String direction) {
        int safePage = Math.max(1, pageNum);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        LambdaQueryWrapper<BizTransferLog> wrapper = new LambdaQueryWrapper<BizTransferLog>();
        if (direction != null && !direction.trim().isEmpty()) {
            wrapper.eq(BizTransferLog::getDirection, direction.trim().toUpperCase());
        }
        wrapper.orderByDesc(BizTransferLog::getId);
        Page<BizTransferLog> page = transferLogMapper.selectPage(new Page<BizTransferLog>(safePage, safeSize), wrapper);
        List<TransferLogVO> records = new ArrayList<TransferLogVO>();
        for (BizTransferLog entity : page.getRecords()) {
            TransferLogVO vo = new TransferLogVO();
            BeanUtils.copyProperties(entity, vo);
            records.add(vo);
        }
        return new PageResultVO<TransferLogVO>(records, page.getTotal(), (long) safePage, (long) safeSize);
    }

    private void checkDeckExportQuota(Long userId) {
        String today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String key = DECK_EXPORT_LIMIT_PREFIX + userId + ":" + today;
        Long used = stringRedisTemplate.opsForValue().increment(key);
        if (used != null && used == 1L) {
            stringRedisTemplate.expire(key, 25, TimeUnit.HOURS);
        }
        if (used != null && used > DECK_DAILY_EXPORT_LIMIT) {
            throw new BusinessException("今日个人卡组导出次数已达上限(" + DECK_DAILY_EXPORT_LIMIT + "次)");
        }
    }

    private List<BizCard> queryCardsForExport(Long subjectId, Long chapterId, Long tagId) {
        Set<Long> tagCardIds = null;
        if (tagId != null) {
            List<BizCardTag> rels = cardTagMapper.selectList(
                    new LambdaQueryWrapper<BizCardTag>().eq(BizCardTag::getTagId, tagId));
            tagCardIds = new HashSet<Long>();
            for (BizCardTag rel : rels) {
                tagCardIds.add(rel.getCardId());
            }
            if (tagCardIds.isEmpty()) {
                return Collections.emptyList();
            }
        }
        return cardService.lambdaQuery()
                .eq(subjectId != null, BizCard::getSubjectId, subjectId)
                .eq(chapterId != null, BizCard::getChapterId, chapterId)
                .in(tagCardIds != null, BizCard::getCardId, tagCardIds)
                .eq(BizCard::getAuditStatus, AppConstants.AUDIT_APPROVED)
                .orderByAsc(BizCard::getSubjectId)
                .orderByAsc(BizCard::getChapterId)
                .orderByAsc(BizCard::getCardId)
                .list();
    }

    private List<ImportCardItem> convertCardsToItems(List<BizCard> cards) {
        if (cards == null || cards.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> cardIds = new ArrayList<Long>();
        Set<Long> chapterIds = new HashSet<Long>();
        for (BizCard c : cards) {
            cardIds.add(c.getCardId());
            if (c.getChapterId() != null) {
                chapterIds.add(c.getChapterId());
            }
        }
        Map<Long, List<String>> cardTagsMap = loadCardTagsMap(cardIds);
        Map<Long, String> chapterNameMap = loadChapterPathMap(chapterIds);

        List<ImportCardItem> result = new ArrayList<ImportCardItem>();
        int idx = 0;
        for (BizCard c : cards) {
            ImportCardItem item = new ImportCardItem();
            item.setIndex(idx++);
            item.setFrontContent(c.getFrontContent());
            item.setBackContent(c.getBackContent());
            item.setCardType(c.getCardType() == null ? "QA" : c.getCardType());
            item.setDifficultyLevel(c.getDifficultyLevel() == null ? 3 : c.getDifficultyLevel());
            item.setChapterPath(c.getChapterId() == null ? null : chapterNameMap.get(c.getChapterId()));
            item.setTags(cardTagsMap.containsKey(c.getCardId())
                    ? cardTagsMap.get(c.getCardId()) : Collections.<String>emptyList());
            result.add(item);
        }
        return result;
    }

    private Map<Long, List<String>> loadCardTagsMap(List<Long> cardIds) {
        Map<Long, List<String>> map = new HashMap<Long, List<String>>();
        if (cardIds.isEmpty()) {
            return map;
        }
        List<BizCardTag> rels = cardTagMapper.selectList(
                new LambdaQueryWrapper<BizCardTag>().in(BizCardTag::getCardId, cardIds));
        Set<Long> tagIds = new HashSet<Long>();
        for (BizCardTag r : rels) {
            tagIds.add(r.getTagId());
        }
        if (tagIds.isEmpty()) {
            return map;
        }
        Map<Long, String> tagNames = new HashMap<Long, String>();
        for (BizTag t : tagMapper.selectBatchIds(tagIds)) {
            tagNames.put(t.getTagId(), t.getTagName());
        }
        for (BizCardTag r : rels) {
            String name = tagNames.get(r.getTagId());
            if (name == null) {
                continue;
            }
            List<String> bucket = map.get(r.getCardId());
            if (bucket == null) {
                bucket = new ArrayList<String>();
                map.put(r.getCardId(), bucket);
            }
            bucket.add(name);
        }
        return map;
    }

    private Map<Long, String> loadChapterPathMap(Set<Long> chapterIds) {
        Map<Long, String> map = new HashMap<Long, String>();
        if (chapterIds.isEmpty()) {
            return map;
        }
        List<BizChapter> chapters = chapterMapper.selectBatchIds(chapterIds);
        for (BizChapter c : chapters) {
            map.put(c.getChapterId(), c.getChapterName());
        }
        return map;
    }

    private String resolveExportTitle(Long subjectId, Long chapterId) {
        if (chapterId != null) {
            BizChapter chapter = chapterMapper.selectById(chapterId);
            if (chapter != null) {
                return chapter.getChapterName();
            }
        }
        if (subjectId != null) {
            BizSubject subject = subjectMapper.selectById(subjectId);
            if (subject != null) {
                return subject.getSubjectName();
            }
        }
        return "card_learn_all";
    }

    private void saveTransferLog(Long userId, String direction, String format, String scopeType,
                                 Long scopeId, String fileName, ImportSummaryVO summary) {
        BizTransferLog logEntity = new BizTransferLog();
        logEntity.setUserId(userId == null ? 0L : userId);
        logEntity.setDirection(direction);
        logEntity.setFormat(format);
        logEntity.setScopeType(scopeType);
        logEntity.setScopeId(scopeId);
        logEntity.setFileName(fileName);
        logEntity.setTotalCount(summary.getTotal());
        logEntity.setInsertedCount(summary.getInserted());
        logEntity.setUpdatedCount(summary.getUpdated());
        logEntity.setSkippedCount(summary.getSkipped());
        logEntity.setFailedCount(summary.getFailed());
        transferLogMapper.insert(logEntity);
    }
}
