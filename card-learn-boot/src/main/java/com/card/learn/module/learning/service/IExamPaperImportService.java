package com.card.learn.module.learning.service;

import com.card.learn.module.learning.model.dto.ExamPaperImportCommitDTO;
import com.card.learn.module.learning.model.dto.ExamPaperImportDTO;
import com.card.learn.module.learning.model.vo.ExamPaperExportVO;
import com.card.learn.module.learning.model.vo.ExamPaperImportCommitVO;
import com.card.learn.module.learning.model.vo.ExamPaperImportPreviewVO;

/**
 * 真题试卷批量导入导出服务（v3.1，管理端）
 */
public interface IExamPaperImportService {

    ExamPaperImportPreviewVO preview(ExamPaperImportDTO dto, Long operatorId);

    ExamPaperImportCommitVO commit(ExamPaperImportCommitDTO dto, Long operatorId);

    ExamPaperExportVO export(Long paperId, String format);
}
