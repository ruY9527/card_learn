package com.card.learn.module.content.pipeline;

import com.card.learn.common.constant.PipelineStage;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizPipelineJob;

import java.util.ArrayList;
import java.util.List;

/**
 * 教材抽卡流水线命令行参数构造器（v2.4 从 BookPipelineRunner 拆分）
 * <p>纯参数数组构造，严禁包含任何 API Key 或 shell 拼接。</p>
 */
public final class BookPipelineCommandBuilder {

    private BookPipelineCommandBuilder() {
    }

    public static List<String> build(PipelineRuntimeConfig.Snapshot cfg,
                                     BizPipelineJob job,
                                     PipelineStage stage,
                                     boolean force) {
        BookPipelineRunner.validateBookSlug(job.getBookSlug());
        List<String> cmd = new ArrayList<String>();
        cmd.add(cfg.getPythonBin());
        cmd.add(cfg.getPipelineCliFile().getPath());
        cmd.add(stage.getCliCommand());

        if (stage == PipelineStage.PARSE) {
            cmd.add(job.getSourceFilePath());
            appendCommonArgs(cmd, cfg, job);
            cmd.add("--parser");
            cmd.add(BookPipelineRunner.normalizeParserMode(job.getParserMode()));
            if (force) {
                cmd.add("--force");
            }
        } else if (stage == PipelineStage.CHUNK) {
            appendCommonArgs(cmd, cfg, job);
            if (job.getSubjectId() != null) {
                cmd.add("--subject-id");
                cmd.add(String.valueOf(job.getSubjectId()));
            }
            if (force) {
                cmd.add("--force");
            }
        } else if (stage == PipelineStage.EXTRACT) {
            appendCommonArgs(cmd, cfg, job);
            if (force) {
                cmd.add("--force");
            }
        } else if (stage == PipelineStage.VALIDATE) {
            appendCommonArgs(cmd, cfg, job);
            if (job.getEnableJudge() != null && job.getEnableJudge() == 1) {
                cmd.add("--enable-judge");
            }
        } else {
            throw new BusinessException("不支持的流水线执行阶段: " + stage.getCode());
        }
        return cmd;
    }

    private static final int MAX_LOG_TAIL_CHARS = 3800;

    private static void appendCommonArgs(List<String> cmd, PipelineRuntimeConfig.Snapshot cfg, BizPipelineJob job) {
        cmd.add("--work-dir");
        cmd.add(cfg.getWorkDir());
        cmd.add("--book");
        cmd.add(job.getBookSlug());
    }

    /** 从 pipeline_cli.py 标准输出提取最后一个 JSON 统计块 */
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

    /** 脱敏日志中的 API Key 并截断保留尾部内容 */
    public static String sanitizeLogTail(String rawLog, String apiKey) {
        if (rawLog == null) {
            return "";
        }
        String sanitized = rawLog;
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            sanitized = sanitized.replace(apiKey, "***REDACTED***");
        }
        return sanitized.length() > MAX_LOG_TAIL_CHARS
                ? sanitized.substring(sanitized.length() - MAX_LOG_TAIL_CHARS)
                : sanitized;
    }
}
