package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.DuplicateStrategy;
import com.card.learn.common.constant.TransferFormat;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.mapper.BizSubjectMapper;
import com.card.learn.module.content.mapper.BizTransferLogMapper;
import com.card.learn.module.content.model.dto.ImportCommitDTO;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizTransferLog;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportPreviewVO;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.TransferLogVO;
import com.card.learn.module.content.service.ICardTransferService;
import com.card.learn.module.content.transfer.CardBatchImportSupport;
import com.card.learn.module.content.transfer.CardFileExporter;
import com.card.learn.module.content.transfer.CardFileParser;
import com.card.learn.module.content.transfer.CardTransferExportSupport;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 多格式批量导入导出服务实现（v1.7 Phase 3，v4.0 拆分导出辅助逻辑）
 */
@Service
@RequiredArgsConstructor
public class CardTransferServiceImpl implements ICardTransferService {

    private static final String PREVIEW_KEY_PREFIX = "transfer:preview:";
    private static final int MAX_PREVIEW_ITEMS = 50;

    private final CardFileParser fileParser;
    private final CardFileExporter fileExporter;
    private final CardBatchImportSupport batchImportSupport;
    private final CardTransferExportSupport exportSupport;
    private final BizSubjectMapper subjectMapper;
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
        exportSupport.saveTransferLog(operatorId, "IMPORT", payload.getDetectedFormat(), "SUBJECT",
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

        List<BizCard> cards = exportSupport.queryCardsForExport(subjectId, chapterId, tagId);
        List<ImportCardItem> items = exportSupport.convertCardsToItems(cards);
        String title = exportSupport.resolveExportTitle(subjectId, chapterId);
        CardFileExporter.ExportPayload payload = fileExporter.export(title, items, targetFormat);

        ImportSummaryVO summary = new ImportSummaryVO();
        summary.setTotal(items.size());
        String scopeType = chapterId != null ? "CHAPTER" : (subjectId != null ? "SUBJECT" : "BATCH");
        Long scopeId = chapterId != null ? chapterId : subjectId;
        exportSupport.saveTransferLog(operatorId, "EXPORT", targetFormat.getCode(), scopeType, scopeId, payload.getFileName(), summary);
        return payload;
    }

    @Override
    public CardFileExporter.ExportPayload exportUserDeck(Long userId, Long deckId, String format) {
        if (userId == null) {
            throw new BusinessException("请先登录");
        }
        exportSupport.checkDeckExportQuota(userId);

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
                : exportSupport.queryApprovedDeckCards(cardIds);

        List<ImportCardItem> items = exportSupport.convertCardsToItems(cards);
        CardFileExporter.ExportPayload payload = fileExporter.export(deckTitle, items, targetFormat);

        ImportSummaryVO summary = new ImportSummaryVO();
        summary.setTotal(items.size());
        exportSupport.saveTransferLog(userId, "EXPORT", targetFormat.getCode(), "DECK", deckId, payload.getFileName(), summary);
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
}
