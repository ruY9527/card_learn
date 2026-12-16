package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.DuplicateStrategy;
import com.card.learn.common.constant.PipelineJobStatus;
import com.card.learn.common.constant.PipelineStage;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.PageResultVO;
import com.card.learn.module.content.mapper.BizPipelineJobMapper;
import com.card.learn.module.content.mapper.BizPipelineStageLogMapper;
import com.card.learn.module.content.mapper.BizSubjectMapper;
import com.card.learn.module.content.model.dto.PipelineCommitDTO;
import com.card.learn.module.content.model.dto.PipelineJobQueryDTO;
import com.card.learn.module.content.model.dto.PipelineRetryDTO;
import com.card.learn.module.content.model.entity.BizPipelineJob;
import com.card.learn.module.content.model.entity.BizPipelineStageLog;
import com.card.learn.module.content.model.entity.BizSubject;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.ImportSummaryVO;
import com.card.learn.module.content.model.vo.PipelineJobDetailVO;
import com.card.learn.module.content.model.vo.PipelineJobVO;
import com.card.learn.module.content.model.vo.PipelineStageLogVO;
import com.card.learn.module.content.pipeline.BookPipelineRunner;
import com.card.learn.module.content.pipeline.PipelineArtifactReader;
import com.card.learn.module.content.pipeline.PipelineRuntimeConfig;
import com.card.learn.module.content.service.IBizPipelineJobService;
import com.card.learn.module.content.transfer.CardBatchImportSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 教材抽卡异步流水线服务实现（v1.7）
 */
@Service
@RequiredArgsConstructor
public class BizPipelineJobServiceImpl implements IBizPipelineJobService {

    private static final Set<String> ALLOWED_EXTENSIONS = new HashSet<String>(
            Arrays.asList(".pdf", ".epub", ".md", ".txt"));

    private final BizPipelineJobMapper jobMapper;
    private final BizPipelineStageLogMapper stageLogMapper;
    private final BizSubjectMapper subjectMapper;
    private final PipelineRuntimeConfig runtimeConfig;
    private final BookPipelineRunner pipelineRunner;
    private final PipelineArtifactReader artifactReader;
    private final CardBatchImportSupport batchImportSupport;

    @Override
    public PipelineJobVO createAndStartJob(MultipartFile file, Long subjectId, String parserMode,
                                           Boolean enableJudge, String bookSlug, Long operatorId) {
        PipelineRuntimeConfig.Snapshot cfg = runtimeConfig.load();
        if (!cfg.isEnabled()) {
            throw new BusinessException("后台教材抽卡流水线未开启，请先在系统配置中开启 pipeline.enabled");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请上传教材或讲义文件");
        }
        if (subjectId == null || subjectMapper.selectById(subjectId) == null) {
            throw new BusinessException("目标科目不存在");
        }
        long maxBytes = (long) cfg.getMaxFileSizeMb() * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BusinessException("上传文件超过大小限制(" + cfg.getMaxFileSizeMb() + "MB)");
        }

        String originalName = file.getOriginalFilename() == null ? "book.md" : file.getOriginalFilename().trim();
        String ext = extractAllowedExtension(originalName);
        String safeParser = BookPipelineRunner.normalizeParserMode(parserMode);
        String slug = resolveUniqueSlug(bookSlug);

        File uploadDir = cfg.getUploadDirFile();
        if (!uploadDir.exists() && !uploadDir.mkdirs()) {
            throw new BusinessException("创建上传目录失败");
        }
        String storedFileName = UUID.randomUUID().toString().replace("-", "") + ext;
        File storedFile = BookPipelineRunner.resolveSafeChild(uploadDir, storedFileName);
        try {
            file.transferTo(storedFile);
        } catch (IOException e) {
            throw new BusinessException("保存上传文件失败: " + e.getMessage());
        }

        BizPipelineJob job = new BizPipelineJob();
        job.setBookSlug(slug);
        job.setSourceFileName(originalName.length() > 250 ? originalName.substring(0, 250) : originalName);
        job.setSourceFilePath(storedFile.getAbsolutePath());
        job.setFileSizeBytes(file.getSize());
        job.setSubjectId(subjectId);
        job.setParserMode(safeParser);
        job.setEnableJudge(Boolean.TRUE.equals(enableJudge) ? 1 : 0);
        job.setStatus(PipelineJobStatus.PENDING.getCode());
        job.setCurrentStage(PipelineStage.PARSE.getCode());
        job.setProgressPercent(0);
        job.setTotalChunks(0);
        job.setPassedCount(0);
        job.setReviewCount(0);
        job.setRejectedCount(0);
        job.setCommittedCount(0);
        job.setCreateBy(operatorId);
        jobMapper.insert(job);

        pipelineRunner.executeAsync(job.getJobId(), PipelineStage.PARSE, false);
        return toJobVO(job, loadSubjectNameMap(Collections.singletonList(subjectId)));
    }

    @Override
    public PageResultVO<PipelineJobVO> pageJobs(PipelineJobQueryDTO queryDTO) {
        int pageNum = queryDTO == null || queryDTO.getPageNum() == null ? 1 : Math.max(1, queryDTO.getPageNum());
        int pageSize = queryDTO == null || queryDTO.getPageSize() == null ? 10 : Math.min(100, Math.max(1, queryDTO.getPageSize()));

        LambdaQueryWrapper<BizPipelineJob> wrapper = new LambdaQueryWrapper<BizPipelineJob>();
        if (queryDTO != null) {
            if (queryDTO.getSubjectId() != null) {
                wrapper.eq(BizPipelineJob::getSubjectId, queryDTO.getSubjectId());
            }
            if (queryDTO.getStatus() != null && !queryDTO.getStatus().trim().isEmpty()) {
                wrapper.eq(BizPipelineJob::getStatus, queryDTO.getStatus().trim().toUpperCase());
            }
        }
        wrapper.orderByDesc(BizPipelineJob::getJobId);

        Page<BizPipelineJob> page = jobMapper.selectPage(new Page<BizPipelineJob>(pageNum, pageSize), wrapper);
        List<Long> subjectIds = new ArrayList<Long>();
        for (BizPipelineJob j : page.getRecords()) {
            if (j.getSubjectId() != null) {
                subjectIds.add(j.getSubjectId());
            }
        }
        Map<Long, String> subjectMap = loadSubjectNameMap(subjectIds);
        List<PipelineJobVO> records = new ArrayList<PipelineJobVO>();
        for (BizPipelineJob j : page.getRecords()) {
            records.add(toJobVO(j, subjectMap));
        }
        return new PageResultVO<PipelineJobVO>(records, page.getTotal(), (long) pageNum, (long) pageSize);
    }

    @Override
    public PipelineJobDetailVO getJobDetail(Long jobId) {
        BizPipelineJob job = requireJob(jobId);
        Map<Long, String> subjectMap = loadSubjectNameMap(Collections.singletonList(job.getSubjectId()));
        PipelineJobDetailVO detail = new PipelineJobDetailVO();
        BeanUtils.copyProperties(toJobVO(job, subjectMap), detail);
        detail.setQaReportMd(job.getQaReportMd());

        List<BizPipelineStageLog> logs = stageLogMapper.selectList(
                new LambdaQueryWrapper<BizPipelineStageLog>()
                        .eq(BizPipelineStageLog::getJobId, jobId)
                        .orderByAsc(BizPipelineStageLog::getId));
        List<PipelineStageLogVO> logVOs = new ArrayList<PipelineStageLogVO>();
        for (BizPipelineStageLog logEntity : logs) {
            PipelineStageLogVO vo = new PipelineStageLogVO();
            BeanUtils.copyProperties(logEntity, vo);
            logVOs.add(vo);
        }
        detail.setStageLogs(logVOs);
        return detail;
    }

    @Override
    public void retryJob(Long jobId, PipelineRetryDTO retryDTO) {
        BizPipelineJob job = requireJob(jobId);
        PipelineJobStatus status = PipelineJobStatus.fromCode(job.getStatus());
        if (status == PipelineJobStatus.RUNNING || status == PipelineJobStatus.PENDING) {
            throw new BusinessException("任务正在排队或执行中，无法重试");
        }
        PipelineStage startStage = retryDTO != null && retryDTO.getFromStage() != null
                ? PipelineStage.fromCode(retryDTO.getFromStage())
                : PipelineStage.fromCode(job.getCurrentStage());
        if (startStage == null || startStage == PipelineStage.COMMIT) {
            startStage = PipelineStage.PARSE;
        }
        boolean force = retryDTO != null && Boolean.TRUE.equals(retryDTO.getForce());
        job.setStatus(PipelineJobStatus.PENDING.getCode());
        job.setErrorMsg(null);
        job.setFinishTime(null);
        jobMapper.updateById(job);

        pipelineRunner.executeAsync(jobId, startStage, force);
    }

    @Override
    public void cancelJob(Long jobId) {
        BizPipelineJob job = requireJob(jobId);
        PipelineJobStatus status = PipelineJobStatus.fromCode(job.getStatus());
        if (status != PipelineJobStatus.PENDING && status != PipelineJobStatus.RUNNING) {
            throw new BusinessException("仅排队中或执行中的任务支持取消");
        }
        pipelineRunner.cancel(jobId);
        job.setStatus(PipelineJobStatus.CANCELLED.getCode());
        job.setErrorMsg("任务已被管理员取消");
        job.setFinishTime(LocalDateTime.now());
        jobMapper.updateById(job);
    }

    @Override
    public void deleteJob(Long jobId, boolean cleanFiles) {
        BizPipelineJob job = requireJob(jobId);
        PipelineJobStatus status = PipelineJobStatus.fromCode(job.getStatus());
        if (status == PipelineJobStatus.RUNNING || status == PipelineJobStatus.PENDING) {
            throw new BusinessException("请先取消运行中的任务再删除");
        }
        stageLogMapper.delete(new LambdaQueryWrapper<BizPipelineStageLog>()
                .eq(BizPipelineStageLog::getJobId, jobId));
        jobMapper.deleteById(jobId);

        if (cleanFiles) {
            PipelineRuntimeConfig.Snapshot cfg = runtimeConfig.load();
            File bookDir = BookPipelineRunner.resolveSafeChild(cfg.getWorkDirFile(), job.getBookSlug());
            deleteRecursively(bookDir);
        }
    }

    @Override
    public PageResultVO<ImportCardItem> listGradeCards(Long jobId, String grade, int pageNum, int pageSize) {
        BizPipelineJob job = requireJob(jobId);
        List<ImportCardItem> all = artifactReader.readGradeCards(job.getBookSlug(), grade);
        batchImportSupport.markDuplicates(job.getSubjectId(), all);

        int safePage = Math.max(1, pageNum);
        int safeSize = Math.min(100, Math.max(1, pageSize));
        int from = Math.min((safePage - 1) * safeSize, all.size());
        int to = Math.min(from + safeSize, all.size());
        return new PageResultVO<ImportCardItem>(
                new ArrayList<ImportCardItem>(all.subList(from, to)), (long) all.size(), (long) safePage, (long) safeSize);
    }

    @Override
    public ImportSummaryVO commitGradeCards(Long jobId, PipelineCommitDTO commitDTO, Long operatorId) {
        BizPipelineJob job = requireJob(jobId);
        if (commitDTO == null) {
            throw new BusinessException("提交参数不能为空");
        }
        List<ImportCardItem> all = artifactReader.readGradeCards(job.getBookSlug(), commitDTO.getGrade());
        if (all.isEmpty()) {
            throw new BusinessException("当前分档没有可提交的候选卡片");
        }

        List<ImportCardItem> targetList;
        if (commitDTO.getSelectedIndexes() != null && !commitDTO.getSelectedIndexes().isEmpty()) {
            Set<Integer> idxSet = new HashSet<Integer>(commitDTO.getSelectedIndexes());
            targetList = new ArrayList<ImportCardItem>();
            for (ImportCardItem item : all) {
                if (idxSet.contains(item.getIndex())) {
                    targetList.add(item);
                }
            }
        } else {
            targetList = all;
        }

        ImportSummaryVO summary = batchImportSupport.commitBatch(
                job.getSubjectId(),
                targetList,
                commitDTO.getTarget(),
                DuplicateStrategy.fromCode(commitDTO.getDuplicateStrategy()),
                !Boolean.FALSE.equals(commitDTO.getAutoCreateChapter()),
                operatorId);

        int added = summary.getInserted() + summary.getUpdated() + summary.getDrafted();
        job.setCommittedCount((job.getCommittedCount() == null ? 0 : job.getCommittedCount()) + added);
        jobMapper.updateById(job);
        return summary;
    }

    private BizPipelineJob requireJob(Long jobId) {
        BizPipelineJob job = jobMapper.selectById(jobId);
        if (job == null) {
            throw new BusinessException("流水线任务不存在: " + jobId);
        }
        return job;
    }

    private String extractAllowedExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String ext = dot >= 0 ? fileName.substring(dot).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException("仅支持上传 .pdf / .epub / .md / .txt 文件");
        }
        return ext;
    }

    private String resolveUniqueSlug(String rawSlug) {
        String slug;
        if (rawSlug != null && !rawSlug.trim().isEmpty()) {
            slug = rawSlug.trim();
            BookPipelineRunner.validateBookSlug(slug);
        } else {
            slug = "book_" + System.currentTimeMillis();
        }
        Long count = jobMapper.selectCount(new LambdaQueryWrapper<BizPipelineJob>()
                .eq(BizPipelineJob::getBookSlug, slug));
        if (count != null && count > 0) {
            throw new BusinessException("bookSlug 已存在，请更换标识: " + slug);
        }
        return slug;
    }

    private Map<Long, String> loadSubjectNameMap(List<Long> subjectIds) {
        Map<Long, String> map = new HashMap<Long, String>();
        if (subjectIds == null || subjectIds.isEmpty()) {
            return map;
        }
        List<BizSubject> subjects = subjectMapper.selectBatchIds(new HashSet<Long>(subjectIds));
        for (BizSubject s : subjects) {
            map.put(s.getSubjectId(), s.getSubjectName());
        }
        return map;
    }

    private PipelineJobVO toJobVO(BizPipelineJob job, Map<Long, String> subjectMap) {
        PipelineJobVO vo = new PipelineJobVO();
        BeanUtils.copyProperties(job, vo);
        vo.setSubjectName(subjectMap.get(job.getSubjectId()));
        return vo;
    }

    private void deleteRecursively(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        file.delete();
    }
}
