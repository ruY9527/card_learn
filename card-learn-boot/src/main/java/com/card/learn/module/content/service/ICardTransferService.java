package com.card.learn.module.content.service;

import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.model.dto.ImportCommitDTO;
import com.card.learn.module.content.model.vo.ImportPreviewVO;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.TransferLogVO;
import com.card.learn.module.content.transfer.CardFileExporter;
import org.springframework.web.multipart.MultipartFile;

/**
 * 多格式批量导入导出服务（v1.7 Phase 3）
 */
public interface ICardTransferService {

    /** 上传文件执行 Dry-Run 预演解析与重复检测 */
    ImportPreviewVO previewImport(MultipartFile file, Long subjectId, String format, Long operatorId);

    /** 根据 previewToken 确认提交入库 */
    ImportSummaryVO commitImport(ImportCommitDTO dto, Long operatorId);

    /** 管理端按科目/章节/标签批量导出 */
    CardFileExporter.ExportPayload exportAdminCards(Long subjectId, Long chapterId, Long tagId,
                                                    String format, Long operatorId);

    /** 学习端导出个人卡组（校验归属权 + 每日频控） */
    CardFileExporter.ExportPayload exportUserDeck(Long userId, Long deckId, String format);

    /** 分页查询导入导出审计日志 */
    PageResultVO<TransferLogVO> pageTransferLogs(int pageNum, int pageSize, String direction);
}
