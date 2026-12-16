package com.card.learn.module.content.service;

import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.model.dto.PipelineCommitDTO;
import com.card.learn.module.content.model.dto.PipelineJobQueryDTO;
import com.card.learn.module.content.model.dto.PipelineRetryDTO;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.PipelineJobDetailVO;
import com.card.learn.module.content.model.vo.PipelineJobVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 教材抽卡异步流水线服务（v1.7 Phase 1 + Phase 2）
 */
public interface IBizPipelineJobService {

    /** 上传教材并创建异步抽卡任务 */
    PipelineJobVO createAndStartJob(MultipartFile file, Long subjectId, String parserMode,
                                    Boolean enableJudge, String bookSlug, Long operatorId);

    /** 分页查询流水线任务 */
    PageResultVO<PipelineJobVO> pageJobs(PipelineJobQueryDTO queryDTO);

    /** 查询任务详情（含各阶段日志与质检报告） */
    PipelineJobDetailVO getJobDetail(Long jobId);

    /** 断点续跑失败/已取消的任务 */
    void retryJob(Long jobId, PipelineRetryDTO retryDTO);

    /** 取消排队中或运行中的任务 */
    void cancelJob(Long jobId);

    /** 删除已结束任务（可选清理工作目录） */
    void deleteJob(Long jobId, boolean cleanFiles);

    /** 分页读取指定分档（passed/review/rejected）候选卡片 */
    PageResultVO<ImportCardItem> listGradeCards(Long jobId, String grade, int pageNum, int pageSize);

    /** 提交候选卡入库（直发正式表或推送审批流） */
    ImportSummaryVO commitGradeCards(Long jobId, PipelineCommitDTO commitDTO, Long operatorId);
}
