package com.card.learn.module.content.pipeline;

import com.card.learn.common.constant.PipelineJobStatus;
import com.card.learn.common.constant.PipelineStage;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.module.ai.service.AiConfigService;
import com.card.learn.module.content.mapper.BizPipelineJobMapper;
import com.card.learn.module.content.mapper.BizPipelineStageLogMapper;
import com.card.learn.module.content.model.entity.BizPipelineJob;
import com.card.learn.module.content.model.entity.BizPipelineStageLog;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;

/**
 * 教材抽卡流水线异步子进程执行器（v1.7）
 * <p>安全要点：
 * 1. bookSlug 严格白名单正则校验；
 * 2. 所有路径操作校验 canonicalPath 前缀防路径穿越；
 * 3. ProcessBuilder 参数数组形式调用，严禁 shell 拼接；
 * 4. LLM API Key 仅通过子进程环境变量传递，严禁出现在命令行参数或日志中。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookPipelineRunner {

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{2,64}$");
    private static final Set<String> ALLOWED_PARSERS = new HashSet<String>(
            Arrays.asList("auto", "text", "epub", "vlm", "mineru"));
    private static final int MAX_LOG_TAIL_CHARS = 3800;

    private static final List<PipelineStage> EXEC_STAGES = Arrays.asList(
            PipelineStage.PARSE,
            PipelineStage.CHUNK,
            PipelineStage.EXTRACT,
            PipelineStage.VALIDATE
    );

    private final BizPipelineJobMapper jobMapper;
    private final BizPipelineStageLogMapper stageLogMapper;
    private final PipelineRuntimeConfig runtimeConfig;
    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<Long, Process> runningProcesses = new ConcurrentHashMap<Long, Process>();
    private final Set<Long> cancelledJobs = ConcurrentHashMap.newKeySet();
    private final Semaphore concurrencySemaphore = new Semaphore(2);

    /**
     * 校验 bookSlug 合法性（防路径穿越与命令注入）
     */
    public static void validateBookSlug(String slug) {
        if (slug == null || !SLUG_PATTERN.matcher(slug).matches()) {
            throw new BusinessException("bookSlug 仅允许 2-64 位字母、数字、下划线或短横线");
        }
    }

    /**
     * 校验解析模式白名单
     */
    public static String normalizeParserMode(String parserMode) {
        if (parserMode == null || parserMode.trim().isEmpty()) {
            return "auto";
        }
        String lower = parserMode.trim().toLowerCase();
        if (!ALLOWED_PARSERS.contains(lower)) {
            throw new BusinessException("不支持的解析模式: " + parserMode);
        }
        return lower;
    }

    /**
     * 安全解析基目录下的子路径，防止 ../ 路径穿越
     */
    public static File resolveSafeChild(File baseDir, String... segments) {
        try {
            File canonicalBase = baseDir.getCanonicalFile();
            File target = canonicalBase;
            for (String segment : segments) {
                if (segment == null || segment.contains("..") || segment.contains("/") || segment.contains("\\")) {
                    throw new BusinessException("非法文件路径片段");
                }
                target = new File(target, segment);
            }
            File canonicalTarget = target.getCanonicalFile();
            String basePrefix = canonicalBase.getPath();
            if (!basePrefix.endsWith(File.separator)) {
                basePrefix = basePrefix + File.separator;
            }
            if (!canonicalTarget.getPath().equals(canonicalBase.getPath())
                    && !canonicalTarget.getPath().startsWith(basePrefix)) {
                throw new BusinessException("检测到非法路径访问");
            }
            return canonicalTarget;
        } catch (IOException e) {
            throw new BusinessException("路径解析失败: " + e.getMessage());
        }
    }

    /**
     * 构造单个阶段的 ProcessBuilder 参数数组（纯数组，严禁包含 API Key）
     */
    public static List<String> buildStageCommand(PipelineRuntimeConfig.Snapshot cfg,
                                                 BizPipelineJob job,
                                                 PipelineStage stage,
                                                 boolean force) {
        validateBookSlug(job.getBookSlug());
        List<String> cmd = new ArrayList<String>();
        cmd.add(cfg.getPythonBin());
        cmd.add(cfg.getPipelineCliFile().getPath());
        cmd.add(stage.getCliCommand());

        if (stage == PipelineStage.PARSE) {
            cmd.add(job.getSourceFilePath());
            cmd.add("--work-dir");
            cmd.add(cfg.getWorkDir());
            cmd.add("--book");
            cmd.add(job.getBookSlug());
            cmd.add("--parser");
            cmd.add(normalizeParserMode(job.getParserMode()));
            if (force) {
                cmd.add("--force");
            }
        } else if (stage == PipelineStage.CHUNK) {
            cmd.add("--work-dir");
            cmd.add(cfg.getWorkDir());
            cmd.add("--book");
            cmd.add(job.getBookSlug());
            if (job.getSubjectId() != null) {
                cmd.add("--subject-id");
                cmd.add(String.valueOf(job.getSubjectId()));
            }
            if (force) {
                cmd.add("--force");
            }
        } else if (stage == PipelineStage.EXTRACT) {
            cmd.add("--work-dir");
            cmd.add(cfg.getWorkDir());
            cmd.add("--book");
            cmd.add(job.getBookSlug());
            if (force) {
                cmd.add("--force");
            }
        } else if (stage == PipelineStage.VALIDATE) {
            cmd.add("--work-dir");
            cmd.add(cfg.getWorkDir());
            cmd.add("--book");
            cmd.add(job.getBookSlug());
            if (job.getEnableJudge() != null && job.getEnableJudge() == 1) {
                cmd.add("--enable-judge");
            }
        } else {
            throw new BusinessException("不支持的流水线执行阶段: " + stage.getCode());
        }
        return cmd;
    }

    /**
     * 从 pipeline_cli.py 的标准输出中提取最后一个 JSON 统计块
     */
    public static String extractMetricsJson(String stdout) {
        if (stdout == null || stdout.trim().isEmpty()) {
            return null;
        }
        int lastClose = stdout.lastIndexOf('}');
        if (lastClose < 0) {
            return null;
        }
        int depth = 0;
        for (int i = lastClose; i >= 0; i--) {
            char c = stdout.charAt(i);
            if (c == '}') {
                depth++;
            } else if (c == '{') {
                depth--;
                if (depth == 0) {
                    return stdout.substring(i, lastClose + 1).trim();
                }
            }
        }
        return null;
    }

    /**
     * 脱敏日志中的 API Key，并截断保留尾部内容
     */
    public static String sanitizeLogTail(String rawLog, String apiKey) {
        if (rawLog == null) {
            return "";
        }
        String sanitized = rawLog;
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            sanitized = sanitized.replace(apiKey, "***REDACTED***");
        }
        if (sanitized.length() > MAX_LOG_TAIL_CHARS) {
            return sanitized.substring(sanitized.length() - MAX_LOG_TAIL_CHARS);
        }
        return sanitized;
    }

    /**
     * 异步执行流水线任务（支持从指定阶段续跑）
     */
    @Async("pipelineAsyncExecutor")
    public void executeAsync(Long jobId, PipelineStage startStage, boolean forceStartStage) {
        cancelledJobs.remove(jobId);
        boolean acquired = false;
        try {
            concurrencySemaphore.acquire();
            acquired = true;

            BizPipelineJob job = jobMapper.selectById(jobId);
            if (job == null || cancelledJobs.contains(jobId)) {
                return;
            }
            PipelineRuntimeConfig.Snapshot cfg = runtimeConfig.load();
            if (!cfg.getPipelineCliFile().exists()) {
                failJob(job, startStage, "未找到 pipeline_cli.py: " + cfg.getPipelineCliFile().getPath());
                return;
            }

            job.setStatus(PipelineJobStatus.RUNNING.getCode());
            job.setErrorMsg(null);
            if (job.getStartTime() == null) {
                job.setStartTime(LocalDateTime.now());
            }
            jobMapper.updateById(job);

            LlmRuntimeConfig llmCfg = aiConfigService.getRuntimeConfig();
            int startIdx = Math.max(0, EXEC_STAGES.indexOf(startStage == null ? PipelineStage.PARSE : startStage));

            for (int i = startIdx; i < EXEC_STAGES.size(); i++) {
                if (cancelledJobs.contains(jobId)) {
                    markCancelled(job);
                    return;
                }
                PipelineStage stage = EXEC_STAGES.get(i);
                boolean force = (i == startIdx) && forceStartStage;
                boolean ok = runSingleStage(cfg, llmCfg, job, stage, force);
                if (!ok) {
                    return;
                }
            }

            loadQaReportIfPresent(cfg, job);
            job.setStatus(PipelineJobStatus.COMPLETED.getCode());
            job.setProgressPercent(100);
            job.setFinishTime(LocalDateTime.now());
            jobMapper.updateById(job);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            BizPipelineJob job = jobMapper.selectById(jobId);
            if (job != null) {
                markCancelled(job);
            }
        } catch (Exception e) {
            log.error("教材抽卡流水线执行异常, jobId={}", jobId, e);
            BizPipelineJob job = jobMapper.selectById(jobId);
            if (job != null) {
                failJob(job, PipelineStage.fromCode(job.getCurrentStage()), e.getMessage());
            }
        } finally {
            runningProcesses.remove(jobId);
            if (acquired) {
                concurrencySemaphore.release();
            }
        }
    }

    /**
     * 请求取消正在执行的任务
     */
    public void cancel(Long jobId) {
        cancelledJobs.add(jobId);
        Process process = runningProcesses.remove(jobId);
        if (process != null && process.isAlive()) {
            process.destroyForcibly();
        }
    }

    private boolean runSingleStage(PipelineRuntimeConfig.Snapshot cfg,
                                   LlmRuntimeConfig llmCfg,
                                   BizPipelineJob job,
                                   PipelineStage stage,
                                   boolean force) {
        job.setCurrentStage(stage.getCode());
        jobMapper.updateById(job);

        BizPipelineStageLog stageLog = new BizPipelineStageLog();
        stageLog.setJobId(job.getJobId());
        stageLog.setStage(stage.getCode());
        stageLog.setStatus("RUNNING");
        stageLog.setStartTime(LocalDateTime.now());
        stageLogMapper.insert(stageLog);

        long startMs = System.currentTimeMillis();
        String apiKey = llmCfg != null ? llmCfg.getApiKey() : null;
        StringBuilder output = new StringBuilder();
        try {
            List<String> cmd = buildStageCommand(cfg, job, stage, force);
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Map<String, String> env = pb.environment();
            env.put("PYTHONIOENCODING", "utf-8");
            if (llmCfg != null) {
                if (llmCfg.getApiKey() != null && !llmCfg.getApiKey().trim().isEmpty()) {
                    env.put("OPENAI_API_KEY", llmCfg.getApiKey().trim());
                }
                if (llmCfg.getBaseUrl() != null && !llmCfg.getBaseUrl().trim().isEmpty()) {
                    env.put("OPENAI_BASE_URL", llmCfg.getBaseUrl().trim());
                }
                if (llmCfg.getModel() != null && !llmCfg.getModel().trim().isEmpty()) {
                    env.put("OPENAI_MODEL", llmCfg.getModel().trim());
                }
            }

            Process process = pb.start();
            runningProcesses.put(job.getJobId(), process);

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append('\n');
                }
            } finally {
                reader.close();
            }

            int exitCode = process.waitFor();
            long durationMs = System.currentTimeMillis() - startMs;
            String rawOutput = output.toString();
            String metricsJson = extractMetricsJson(rawOutput);

            stageLog.setDurationMs(durationMs);
            stageLog.setFinishTime(LocalDateTime.now());
            stageLog.setLogTail(sanitizeLogTail(rawOutput, apiKey));
            stageLog.setMetricsJson(metricsJson != null && metricsJson.length() <= 1024 ? metricsJson : null);

            if (cancelledJobs.contains(job.getJobId())) {
                stageLog.setStatus("FAILED");
                stageLogMapper.updateById(stageLog);
                markCancelled(job);
                return false;
            }
            if (exitCode != 0) {
                stageLog.setStatus("FAILED");
                stageLogMapper.updateById(stageLog);
                failJob(job, stage, "阶段 " + stage.getCode() + " 退出码非零(" + exitCode + ")");
                return false;
            }

            stageLog.setStatus("SUCCESS");
            stageLogMapper.updateById(stageLog);
            updateJobMetrics(job, stage, metricsJson);
            job.setProgressPercent(stage.getProgressPercent());
            jobMapper.updateById(job);
            return true;
        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - startMs;
            stageLog.setDurationMs(durationMs);
            stageLog.setFinishTime(LocalDateTime.now());
            stageLog.setStatus("FAILED");
            stageLog.setLogTail(sanitizeLogTail(output.toString() + "\n" + e.getMessage(), apiKey));
            stageLogMapper.updateById(stageLog);
            failJob(job, stage, "阶段 " + stage.getCode() + " 执行异常: " + e.getMessage());
            return false;
        } finally {
            runningProcesses.remove(job.getJobId());
        }
    }

    private void updateJobMetrics(BizPipelineJob job, PipelineStage stage, String metricsJson) {
        if (metricsJson == null) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(metricsJson);
            if (stage == PipelineStage.CHUNK) {
                int chunks = node.path("total_chunks").asInt(node.path("chunks").asInt(0));
                if (chunks > 0) {
                    job.setTotalChunks(chunks);
                }
            } else if (stage == PipelineStage.VALIDATE) {
                job.setPassedCount(node.path("passed").asInt(node.path("passed_count").asInt(0)));
                job.setReviewCount(node.path("review").asInt(node.path("review_count").asInt(0)));
                job.setRejectedCount(node.path("rejected").asInt(node.path("rejected_count").asInt(0)));
            }
        } catch (Exception e) {
            log.debug("解析阶段统计JSON失败, stage={}: {}", stage, e.getMessage());
        }
    }

    private void loadQaReportIfPresent(PipelineRuntimeConfig.Snapshot cfg, BizPipelineJob job) {
        try {
            File reportFile = resolveSafeChild(cfg.getWorkDirFile(), job.getBookSlug(), "qa_report.md");
            if (reportFile.exists() && reportFile.isFile()) {
                byte[] bytes = Files.readAllBytes(reportFile.toPath());
                job.setQaReportMd(new String(bytes, StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            log.warn("读取 qa_report.md 失败, jobId={}: {}", job.getJobId(), e.getMessage());
        }
    }

    private void failJob(BizPipelineJob job, PipelineStage stage, String errorMsg) {
        job.setStatus(PipelineJobStatus.FAILED.getCode());
        if (stage != null) {
            job.setCurrentStage(stage.getCode());
        }
        String trimmed = errorMsg == null ? "未知错误" : errorMsg;
        if (trimmed.length() > 500) {
            trimmed = trimmed.substring(0, 500);
        }
        job.setErrorMsg(trimmed);
        job.setFinishTime(LocalDateTime.now());
        jobMapper.updateById(job);
    }

    private void markCancelled(BizPipelineJob job) {
        job.setStatus(PipelineJobStatus.CANCELLED.getCode());
        job.setErrorMsg("任务已被管理员取消");
        job.setFinishTime(LocalDateTime.now());
        jobMapper.updateById(job);
    }
}
