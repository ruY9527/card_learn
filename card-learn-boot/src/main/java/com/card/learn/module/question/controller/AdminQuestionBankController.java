package com.card.learn.module.question.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.question.model.dto.PaperImportFromBankDTO;
import com.card.learn.module.question.model.dto.QuestionAiGenerateDTO;
import com.card.learn.module.question.model.dto.QuestionCardRelDTO;
import com.card.learn.module.question.model.dto.QuestionImportDTO;
import com.card.learn.module.question.model.dto.QuestionMaterialSaveDTO;
import com.card.learn.module.question.model.dto.QuestionQueryDTO;
import com.card.learn.module.question.model.dto.QuestionRelAuditBatchDTO;
import com.card.learn.module.question.model.dto.QuestionSaveDTO;
import com.card.learn.module.question.model.dto.QuestionSourceSaveDTO;
import com.card.learn.module.question.model.vo.GeneratedCardDraftVO;
import com.card.learn.module.question.model.vo.QuestionBankHealthVO;
import com.card.learn.module.question.model.vo.QuestionBankStatsVO;
import com.card.learn.module.question.model.vo.QuestionCardLinkVO;
import com.card.learn.module.question.model.vo.QuestionImportPreviewVO;
import com.card.learn.module.question.model.vo.QuestionMaterialVO;
import com.card.learn.module.question.model.vo.QuestionSourceVO;
import com.card.learn.module.question.model.vo.QuestionVO;
import com.card.learn.module.question.service.IQuestionAiBridgeService;
import com.card.learn.module.question.service.IQuestionBankService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 统一题库、题源与题卡双向关联管理端控制器（v7.2）
 */
@RestController
@RequestMapping("/content/question-bank")
@Api(tags = "统一题库与题源管理（管理端）")
@PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin','ROLE_content_editor')")
@RequiredArgsConstructor
public class AdminQuestionBankController {

    private final IQuestionBankService questionBankService;
    private final IQuestionAiBridgeService questionAiBridgeService;
    private final SecurityUtils securityUtils;

    // ================= 概览统计 =================

    @GetMapping("/stats")
    @ApiOperation("获取题库概览统计")
    public Result<QuestionBankStatsVO> getStats() {
        return Result.success(questionBankService.getBankStats(securityUtils.getCurrentUserId()));
    }

    @GetMapping("/health")
    @ApiOperation("获取题库健康度诊断报告")
    @PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin')")
    public Result<QuestionBankHealthVO> getHealth() {
        return Result.success(questionBankService.getQuestionBankHealth());
    }

    @PostMapping("/health/clean-orphans")
    @ApiOperation("一键清理指向已删除卡片的孤儿题卡关联")
    @PreAuthorize("hasAnyAuthority('ROLE_admin','ROLE_system_admin')")
    public Result<Integer> cleanOrphanRelations() {
        return Result.success(questionBankService.cleanOrphanCardRelations());
    }

    // ================= 题源管理 =================

    @GetMapping("/sources")
    @ApiOperation("查询题源列表（含题量统计）")
    public Result<List<QuestionSourceVO>> listSources(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "sourceType", required = false) String sourceType,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return Result.success(questionBankService.listSources(subjectId, sourceType, keyword, false));
    }

    @PostMapping("/sources")
    @ApiOperation("新增题源")
    public Result<QuestionSourceVO> createSource(@RequestBody QuestionSourceSaveDTO dto) {
        return Result.success(questionBankService.createSource(securityUtils.getCurrentUserId(), dto));
    }

    @PutMapping("/sources/{sourceId}")
    @ApiOperation("更新题源")
    public Result<QuestionSourceVO> updateSource(
            @PathVariable Long sourceId,
            @RequestBody QuestionSourceSaveDTO dto) {
        return Result.success(questionBankService.updateSource(sourceId, dto));
    }

    @DeleteMapping("/sources/{sourceId}")
    @ApiOperation("删除题源")
    public Result<Void> deleteSource(@PathVariable Long sourceId) {
        questionBankService.deleteSource(sourceId);
        return Result.success();
    }

    // ================= 共享材料/案例管理 =================

    @GetMapping("/materials")
    @ApiOperation("查询共享材料与案例列表")
    public Result<List<QuestionMaterialVO>> listMaterials(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "sourceId", required = false) Long sourceId) {
        return Result.success(questionBankService.listMaterials(subjectId, sourceId));
    }

    @PostMapping("/materials")
    @ApiOperation("新增共享材料/案例")
    public Result<QuestionMaterialVO> createMaterial(@RequestBody QuestionMaterialSaveDTO dto) {
        return Result.success(questionBankService.createMaterial(securityUtils.getCurrentUserId(), dto));
    }

    @PutMapping("/materials/{materialId}")
    @ApiOperation("更新共享材料/案例")
    public Result<QuestionMaterialVO> updateMaterial(
            @PathVariable Long materialId,
            @RequestBody QuestionMaterialSaveDTO dto) {
        return Result.success(questionBankService.updateMaterial(materialId, dto));
    }

    @DeleteMapping("/materials/{materialId}")
    @ApiOperation("删除共享材料/案例")
    public Result<Void> deleteMaterial(@PathVariable Long materialId) {
        questionBankService.deleteMaterial(materialId);
        return Result.success();
    }

    // ================= 题目 CRUD =================

    @GetMapping("/questions")
    @ApiOperation("多维分页查询题库题目")
    public Result<Page<QuestionVO>> pageQuestions(QuestionQueryDTO query) {
        return Result.success(questionBankService.pageAdminQuestions(query));
    }

    @GetMapping("/questions/{questionId}")
    @ApiOperation("获取题目完整详情（含题源、材料及题卡关联）")
    public Result<QuestionVO> getQuestion(@PathVariable Long questionId) {
        return Result.success(questionBankService.getQuestionDetail(questionId, securityUtils.getCurrentUserId(), true));
    }

    @PostMapping("/questions")
    @ApiOperation("新增题目（支持同步绑定题卡关联）")
    public Result<QuestionVO> createQuestion(@RequestBody QuestionSaveDTO dto) {
        return Result.success(questionBankService.createQuestion(securityUtils.getCurrentUserId(), dto));
    }

    @PutMapping("/questions/{questionId}")
    @ApiOperation("更新题目（支持同步更新题卡关联）")
    public Result<QuestionVO> updateQuestion(
            @PathVariable Long questionId,
            @RequestBody QuestionSaveDTO dto) {
        return Result.success(questionBankService.updateQuestion(questionId, securityUtils.getCurrentUserId(), dto));
    }

    @DeleteMapping("/questions/{questionId}")
    @ApiOperation("删除题目")
    public Result<Void> deleteQuestion(@PathVariable Long questionId) {
        questionBankService.deleteQuestion(questionId);
        return Result.success();
    }

    // ================= 双向题卡语义关联 =================

    @PostMapping("/questions/{questionId}/cards")
    @ApiOperation("为题目新增或更新单条知识卡关联")
    public Result<QuestionCardLinkVO> upsertCardRelation(
            @PathVariable Long questionId,
            @RequestBody QuestionCardRelDTO dto) {
        return Result.success(questionBankService.upsertCardRelation(questionId, securityUtils.getCurrentUserId(), dto));
    }

    @DeleteMapping("/relations/{relId}")
    @ApiOperation("解除单条题卡关联")
    public Result<Void> deleteCardRelation(@PathVariable Long relId) {
        questionBankService.deleteCardRelation(relId);
        return Result.success();
    }

    @PostMapping("/questions/{questionId}/suggest-cards")
    @ApiOperation("智能推荐当前题目最相关的候选知识卡片")
    public Result<List<QuestionCardLinkVO>> suggestCards(
            @PathVariable Long questionId,
            @RequestParam(value = "limit", defaultValue = "5") int limit,
            @RequestParam(value = "persistPending", defaultValue = "false") boolean persistPending) {
        return Result.success(questionBankService.suggestCardLinks(
                questionId, limit, persistPending, securityUtils.getCurrentUserId()));
    }

    @GetMapping("/relations/pending")
    @ApiOperation("分页查看待审核题卡关联建议")
    public Result<Page<QuestionCardLinkVO>> pagePendingRelations(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "15") Integer pageSize) {
        return Result.success(questionBankService.pagePendingRelations(pageNum, pageSize));
    }

    @PostMapping("/relations/audit-batch")
    @ApiOperation("批量通过或驳回题卡关联建议")
    public Result<Integer> batchAuditRelations(@RequestBody QuestionRelAuditBatchDTO dto) {
        return Result.success(questionBankService.batchAuditRelations(dto));
    }

    @GetMapping("/cards/question-counts")
    @ApiOperation("按卡片 ID 列表批量查询关联题目数")
    public Result<Map<Long, Integer>> countByCardIds(@RequestParam("cardIds") List<Long> cardIds) {
        return Result.success(questionBankService.countQuestionsByCardIds(cardIds));
    }

    // ================= v7.3 批量导题 / 全库推卡 / 组卷打通 / AI 双向生产 =================

    @PostMapping("/questions/import/preview")
    @ApiOperation("批量导题预演（JSON/Markdown 解析与 SHA-256 去重校验）")
    public Result<QuestionImportPreviewVO> previewImport(@RequestBody QuestionImportDTO dto) {
        return Result.success(questionBankService.previewImport(dto));
    }

    @PostMapping("/questions/import/commit")
    @ApiOperation("批量导题提交入库（可选自动推卡）")
    public Result<QuestionImportPreviewVO> commitImport(@RequestBody QuestionImportDTO dto) {
        return Result.success(questionBankService.commitImport(securityUtils.getCurrentUserId(), dto));
    }

    @PostMapping("/relations/batch-suggest")
    @ApiOperation("一键扫描未关联卡片的题目并批量生成待审推荐关联")
    public Result<Map<String, Integer>> batchSuggest(
            @RequestParam(value = "subjectId", required = false) Long subjectId,
            @RequestParam(value = "maxQuestions", defaultValue = "30") int maxQuestions) {
        return Result.success(questionBankService.batchSuggestUnlinkedQuestions(
                subjectId, maxQuestions, securityUtils.getCurrentUserId()));
    }

    @PostMapping("/papers/{paperId}/import-questions")
    @ApiOperation("从统一题库多选挑题导入真题/模拟试卷")
    public Result<Integer> importQuestionsToPaper(
            @PathVariable Long paperId,
            @RequestBody PaperImportFromBankDTO dto) {
        return Result.success(questionBankService.importQuestionsToExamPaper(paperId, dto));
    }

    @PostMapping("/ai/generate-from-card")
    @ApiOperation("AI 以卡出题（支持预览草稿或直接落库互链）")
    public Result<List<QuestionSaveDTO>> generateQuestionsFromCard(@RequestBody QuestionAiGenerateDTO dto) {
        return Result.success(questionAiBridgeService.generateQuestionsFromCard(securityUtils.getCurrentUserId(), dto));
    }

    @PostMapping("/ai/generate-card-from-question")
    @ApiOperation("AI 以题生卡（支持预览草稿或直接入卡库并绑定主考关联）")
    public Result<GeneratedCardDraftVO> generateCardFromQuestion(@RequestBody QuestionAiGenerateDTO dto) {
        return Result.success(questionAiBridgeService.generateCardFromQuestion(
                securityUtils.getCurrentUserId(), true, dto));
    }
}
