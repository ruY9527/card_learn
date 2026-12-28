package com.card.learn.module.learning.controller;

import com.card.learn.common.model.Result;
import com.card.learn.infrastructure.security.SecurityUtils;
import com.card.learn.module.learning.model.dto.DeckCardDTO;
import com.card.learn.module.learning.model.dto.DeckFromFavoritesDTO;
import com.card.learn.module.learning.model.dto.DeckFromWrongBookDTO;
import com.card.learn.module.learning.model.dto.UserDeckDTO;
import com.card.learn.module.learning.model.vo.DeckCardVO;
import com.card.learn.module.learning.model.vo.DeckShareVO;
import com.card.learn.module.learning.model.vo.UserDeckVO;
import com.card.learn.module.content.controller.CardTransferController;
import com.card.learn.module.content.service.ICardTransferService;
import com.card.learn.module.content.transfer.CardFileExporter;
import com.card.learn.module.learning.service.IUserDeckService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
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

/**
 * 用户自定义卡组控制器（严格校验归属权，防 IDOR）
 */
@RestController
@RequestMapping("/learning/deck")
@Api(tags = "用户自定义卡组")
@RequiredArgsConstructor
public class UserDeckController {

    private final IUserDeckService deckService;

    private final ICardTransferService cardTransferService;

    private final SecurityUtils securityUtils;

    @GetMapping("/list")
    @ApiOperation("我的卡组列表")
    public Result<List<UserDeckVO>> list() {
        return Result.success(deckService.list(securityUtils.getCurrentUserId()));
    }

    @PostMapping
    @ApiOperation("创建卡组")
    public Result<UserDeckVO> create(@RequestBody @Validated UserDeckDTO dto) {
        return Result.success(deckService.create(securityUtils.getCurrentUserId(), dto));
    }

    @PutMapping("/{deckId}")
    @ApiOperation("编辑卡组")
    public Result<Void> update(@PathVariable Long deckId, @RequestBody @Validated UserDeckDTO dto) {
        dto.setDeckId(deckId);
        deckService.update(securityUtils.getCurrentUserId(), dto);
        return Result.success();
    }

    @DeleteMapping("/{deckId}")
    @ApiOperation("删除卡组")
    public Result<Void> delete(@PathVariable Long deckId) {
        deckService.delete(securityUtils.getCurrentUserId(), deckId);
        return Result.success();
    }

    @GetMapping("/{deckId}/cards")
    @ApiOperation("卡组内卡片")
    public Result<List<DeckCardVO>> listCards(@PathVariable Long deckId) {
        return Result.success(deckService.listCards(securityUtils.getCurrentUserId(), deckId));
    }

    @PostMapping("/{deckId}/cards")
    @ApiOperation("批量加入卡片")
    public Result<Integer> addCards(@PathVariable Long deckId, @RequestBody List<Long> cardIds) {
        DeckCardDTO dto = new DeckCardDTO();
        dto.setDeckId(deckId);
        dto.setCardIds(cardIds);
        return Result.success(deckService.addCards(securityUtils.getCurrentUserId(), dto));
    }

    @DeleteMapping("/{deckId}/cards")
    @ApiOperation("批量移出卡片")
    public Result<Integer> removeCards(@PathVariable Long deckId, @RequestBody List<Long> cardIds) {
        return Result.success(deckService.removeCards(securityUtils.getCurrentUserId(), deckId, cardIds));
    }

    @GetMapping("/share/{shareCode}")
    @ApiOperation("分享码预览")
    public Result<DeckShareVO> previewShare(@PathVariable String shareCode) {
        return Result.success(deckService.previewShare(securityUtils.getCurrentUserId(), shareCode));
    }

    @PostMapping("/clone/{shareCode}")
    @ApiOperation("一键克隆公开卡组")
    public Result<UserDeckVO> clone(@PathVariable String shareCode) {
        return Result.success(deckService.clone(securityUtils.getCurrentUserId(), shareCode));
    }

    @PostMapping("/from-wrong-book")
    @ApiOperation("将错题本一键打包生成私密专项卡组")
    public Result<UserDeckVO> createFromWrongBook(@RequestBody(required = false) DeckFromWrongBookDTO dto) {
        return Result.success(deckService.createFromWrongBook(securityUtils.getCurrentUserId(), dto));
    }

    @PostMapping("/from-favorites")
    @ApiOperation("将收藏夹一键打包生成私密专项卡组")
    public Result<UserDeckVO> createFromFavorites(@RequestBody(required = false) DeckFromFavoritesDTO dto) {
        return Result.success(deckService.createFromFavorites(securityUtils.getCurrentUserId(), dto));
    }

    @PostMapping("/{targetDeckId}/merge-from/{sourceDeckId}")
    @ApiOperation("将源卡组去重合并入目标卡组（v4.5）")
    public Result<UserDeckVO> mergeDecks(@PathVariable Long targetDeckId, @PathVariable Long sourceDeckId) {
        return Result.success(deckService.mergeDecks(securityUtils.getCurrentUserId(), targetDeckId, sourceDeckId));
    }

    @PostMapping("/{deckId}/prune-mastered")
    @ApiOperation("一键移出本卡组中当前用户已掌握的卡片（v4.6）")
    public Result<UserDeckVO> pruneMastered(@PathVariable Long deckId) {
        return Result.success(deckService.pruneMastered(securityUtils.getCurrentUserId(), deckId));
    }

    @PostMapping("/from-exam/{attemptId}")
    @ApiOperation("将已交卷模考中的错题一键打包生成私密专项卡组（v4.7）")
    public Result<UserDeckVO> createFromExamAttempt(@PathVariable Long attemptId) {
        return Result.success(deckService.createFromExamAttempt(securityUtils.getCurrentUserId(), attemptId));
    }

    @GetMapping("/{deckId}/export")
    @ApiOperation("导出个人卡组（Markdown / Anki TSV / JSON）")
    public ResponseEntity<byte[]> exportDeck(
            @PathVariable Long deckId,
            @RequestParam(value = "format", defaultValue = "MARKDOWN") String format) {
        CardFileExporter.ExportPayload payload = cardTransferService.exportUserDeck(
                securityUtils.getCurrentUserId(), deckId, format);
        return CardTransferController.buildDownloadResponse(payload);
    }
}
