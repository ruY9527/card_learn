package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.exam.ExamPaperFileCodec;
import com.card.learn.module.learning.mapper.BizExamPaperMapper;
import com.card.learn.module.learning.mapper.BizExamQuestionMapper;
import com.card.learn.module.learning.model.dto.ExamPaperImportCommitDTO;
import com.card.learn.module.learning.model.dto.ExamPaperImportDTO;
import com.card.learn.module.learning.model.dto.ExamPaperSaveDTO;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.model.entity.BizExamPaper;
import com.card.learn.module.learning.model.entity.BizExamQuestion;
import com.card.learn.module.learning.model.vo.ExamPaperExportVO;
import com.card.learn.module.learning.model.vo.ExamPaperImportCommitVO;
import com.card.learn.module.learning.model.vo.ExamPaperImportPreviewVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamQuestionVO;
import com.card.learn.module.learning.service.IExamPaperImportService;
import com.card.learn.module.learning.service.IExamPaperService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 真题试卷批量导入导出服务实现（v3.1）
 * <p>预演缓存使用操作人隔离键 + 15 分钟 TTL；确认落库单事务并回填总分与题数。</p>
 */
@Service
@RequiredArgsConstructor
public class ExamPaperImportServiceImpl implements IExamPaperImportService {

    private static final String PREVIEW_KEY_PREFIX = "exam:import:preview:";
    private static final int PREVIEW_TTL_MINUTES = 15;
    private static final int MAX_PREVIEW_ITEMS = 20;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ExamPaperFileCodec codec;
    private final IExamPaperService examPaperService;
    private final BizExamPaperMapper paperMapper;
    private final BizExamQuestionMapper questionMapper;
    private final SecurityUtils securityUtils;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public ExamPaperImportPreviewVO preview(ExamPaperImportDTO dto, Long operatorId) {
        requireAdmin(operatorId);
        if (dto == null || dto.getContent() == null || dto.getContent().trim().isEmpty()) {
            throw new BusinessException("请提交要导入的试卷内容");
        }
        ExamPaperFileCodec.ParsedPaper parsed = codec.parse(dto.getContent(), dto.getFormat());
        boolean fatal = false;
        for (ExamPaperImportPreviewVO.RowError err : parsed.getErrors()) {
            if (err.getQuestionNo() == 0) {
                fatal = true;
                break;
            }
        }
        if (fatal) {
            throw new BusinessException(parsed.getErrors().get(0).getMessage());
        }
        if (parsed.getQuestions().isEmpty()) {
            throw new BusinessException("未解析到有效题目，请检查导入格式与逐题错误明细");
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        CachedPreviewPayload payload = new CachedPreviewPayload();
        payload.setMeta(parsed.getMeta());
        payload.setDetectedFormat(parsed.getDetectedFormat());
        payload.setQuestions(parsed.getQuestions());
        try {
            stringRedisTemplate.opsForValue().set(
                    previewKey(operatorId, token),
                    objectMapper.writeValueAsString(payload),
                    PREVIEW_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            throw new BusinessException("缓存导入预演数据失败，请稍后重试");
        }

        ExamPaperImportPreviewVO vo = new ExamPaperImportPreviewVO();
        vo.setPreviewToken(token);
        vo.setDetectedFormat(parsed.getDetectedFormat());
        vo.setMeta(parsed.getMeta());
        vo.setTotalCount(parsed.getTotalCount());
        vo.setErrorCount(parsed.getErrors().size());
        vo.setErrors(parsed.getErrors());
        int limit = Math.min(MAX_PREVIEW_ITEMS, parsed.getQuestions().size());
        vo.setPreviewItems(new ArrayList<ExamQuestionSaveDTO>(parsed.getQuestions().subList(0, limit)));
        vo.setCreatedAt(LocalDateTime.now().format(TIME_FORMATTER));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ExamPaperImportCommitVO commit(ExamPaperImportCommitDTO dto, Long operatorId) {
        requireAdmin(operatorId);
        if (dto == null || dto.getPreviewToken() == null || dto.getPreviewToken().trim().isEmpty()) {
            throw new BusinessException("缺少预演令牌，请先执行导入预演");
        }
        String key = previewKey(operatorId, dto.getPreviewToken().trim());
        String raw;
        try {
            raw = stringRedisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            throw new BusinessException("读取导入预演缓存失败，请稍后重试");
        }
        if (raw == null || raw.trim().isEmpty()) {
            throw new BusinessException("预演数据已过期或不属于当前操作人，请重新预演");
        }
        CachedPreviewPayload payload;
        try {
            payload = objectMapper.readValue(raw, CachedPreviewPayload.class);
        } catch (Exception e) {
            throw new BusinessException("预演数据解析失败，请重新预演");
        }
        if (payload == null || payload.getMeta() == null || payload.getQuestions() == null
                || payload.getQuestions().isEmpty()) {
            throw new BusinessException("预演数据无效，请重新预演");
        }

        ExamPaperImportPreviewVO.PaperMeta meta = payload.getMeta();
        ExamPaperSaveDTO paperDto = new ExamPaperSaveDTO();
        paperDto.setTitle(meta.getTitle());
        paperDto.setSubjectId(meta.getSubjectId());
        paperDto.setExamYear(meta.getExamYear());
        paperDto.setPaperType(meta.getPaperType());
        paperDto.setDurationMinutes(meta.getDurationMinutes());
        paperDto.setStatus(Boolean.TRUE.equals(dto.getPublishImmediately()) ? "PUBLISHED" : "DRAFT");
        ExamPaperVO created = examPaperService.createPaper(operatorId, paperDto);

        int added = examPaperService.addQuestions(created.getPaperId(), payload.getQuestions());
        BizExamPaper finalPaper = paperMapper.selectById(created.getPaperId());
        try {
            stringRedisTemplate.delete(key);
        } catch (Exception ignored) {
            // 缓存删除失败不影响已落库事务
        }
        ExamPaperImportCommitVO vo = new ExamPaperImportCommitVO();
        vo.setPaperId(created.getPaperId());
        vo.setTitle(finalPaper == null ? created.getTitle() : finalPaper.getTitle());
        vo.setQuestionCount(added);
        vo.setTotalScore(finalPaper == null ? created.getTotalScore() : finalPaper.getTotalScore());
        vo.setStatus(finalPaper == null ? created.getStatus() : finalPaper.getStatus());
        return vo;
    }

    @Override
    public ExamPaperExportVO export(Long paperId, String format) {
        requireAdmin(securityUtils.getCurrentUserId());
        if (paperId == null) {
            throw new BusinessException("试卷 ID 不能为空");
        }
        BizExamPaper paper = paperMapper.selectById(paperId);
        if (paper == null) {
            throw new BusinessException("试卷不存在");
        }
        String normalized = format == null || format.trim().isEmpty() ? "JSON" : format.trim().toUpperCase();
        if (!"JSON".equals(normalized) && !"MARKDOWN".equals(normalized) && !"MD".equals(normalized)) {
            throw new BusinessException("导出格式仅支持 json 或 markdown");
        }
        List<BizExamQuestion> entities = questionMapper.selectList(
                new LambdaQueryWrapper<BizExamQuestion>()
                        .eq(BizExamQuestion::getPaperId, paperId)
                        .orderByAsc(BizExamQuestion::getQuestionNo)
                        .orderByAsc(BizExamQuestion::getQuestionId));
        List<ExamQuestionVO> questions = new ArrayList<ExamQuestionVO>(entities.size());
        for (BizExamQuestion q : entities) {
            ExamQuestionVO vo = new ExamQuestionVO();
            vo.setQuestionNo(q.getQuestionNo());
            vo.setQuestionType(q.getQuestionType());
            vo.setStem(q.getStem());
            vo.setOptionsJson(q.getOptionsJson());
            vo.setAnswer(q.getAnswer());
            vo.setAnalysis(q.getAnalysis());
            vo.setScore(q.getScore());
            vo.setDifficultyLevel(q.getDifficultyLevel());
            questions.add(vo);
        }
        ExamPaperVO paperVO = new ExamPaperVO();
        paperVO.setPaperId(paper.getPaperId());
        paperVO.setSubjectId(paper.getSubjectId());
        paperVO.setTitle(paper.getTitle());
        paperVO.setExamYear(paper.getExamYear());
        paperVO.setPaperType(paper.getPaperType());
        paperVO.setDurationMinutes(paper.getDurationMinutes());
        paperVO.setTotalScore(paper.getTotalScore());
        paperVO.setQuestionCount(paper.getQuestionCount());
        paperVO.setStatus(paper.getStatus());

        String content;
        String ext;
        try {
            if ("JSON".equals(normalized)) {
                content = codec.exportJson(paperVO, questions);
                ext = "json";
            } else {
                content = codec.exportMarkdown(paperVO, questions);
                ext = "md";
            }
        } catch (Exception e) {
            throw new BusinessException("导出试卷失败");
        }
        ExamPaperExportVO result = new ExamPaperExportVO();
        result.setFormat("MD".equals(normalized) ? "MARKDOWN" : normalized);
        result.setFileName(sanitizeFileName(paper.getTitle()) + "_" + paperId + "." + ext);
        result.setContent(content);
        return result;
    }

    private void requireAdmin(Long operatorId) {
        if (operatorId == null || !securityUtils.isAdmin()) {
            throw new BusinessException("仅管理员可执行试卷导入导出");
        }
    }

    private String previewKey(Long operatorId, String token) {
        return PREVIEW_KEY_PREFIX + operatorId + ":" + token;
    }

    private String sanitizeFileName(String title) {
        String safe = title == null ? "exam_paper" : title.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_").trim();
        return safe.isEmpty() ? "exam_paper" : safe;
    }

    @Data
    public static class CachedPreviewPayload {
        private String detectedFormat;
        private ExamPaperImportPreviewVO.PaperMeta meta;
        private List<ExamQuestionSaveDTO> questions;
    }
}
