package com.card.learn.module.content.pipeline;

import com.card.learn.module.system.service.ISysConfigService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.File;

/**
 * 教材抽卡流水线运行期配置（动态读取 sys_config 中的 pipeline.*）
 */
@Component
@RequiredArgsConstructor
public class PipelineRuntimeConfig {

    public static final String KEY_ENABLED = "pipeline.enabled";
    public static final String KEY_PYTHON_BIN = "pipeline.python_bin";
    public static final String KEY_SCRIPT_DIR = "pipeline.script_dir";
    public static final String KEY_WORK_DIR = "pipeline.work_dir";
    public static final String KEY_UPLOAD_DIR = "pipeline.upload_dir";
    public static final String KEY_MAX_FILE_SIZE_MB = "pipeline.max_file_size_mb";
    public static final String KEY_MAX_CONCURRENT_JOBS = "pipeline.max_concurrent_jobs";

    private final ISysConfigService sysConfigService;

    @Data
    public static class Snapshot {
        private boolean enabled;
        private String pythonBin;
        private String scriptDir;
        private String workDir;
        private String uploadDir;
        private int maxFileSizeMb;
        private int maxConcurrentJobs;

        public File getWorkDirFile() {
            return new File(workDir);
        }

        public File getUploadDirFile() {
            return new File(uploadDir);
        }

        public File getPipelineCliFile() {
            return new File(scriptDir, "pipeline_cli.py");
        }
    }

    public Snapshot load() {
        Snapshot s = new Snapshot();
        s.setEnabled("true".equalsIgnoreCase(getOrDefault(KEY_ENABLED, "false")));
        s.setPythonBin(getOrDefault(KEY_PYTHON_BIN, "python"));
        s.setScriptDir(getOrDefault(KEY_SCRIPT_DIR, "scripts"));
        s.setWorkDir(getOrDefault(KEY_WORK_DIR, "scripts/work_dir"));
        s.setUploadDir(getOrDefault(KEY_UPLOAD_DIR, "uploads/books"));
        s.setMaxFileSizeMb(parseInt(getOrDefault(KEY_MAX_FILE_SIZE_MB, "50"), 50, 1, 500));
        s.setMaxConcurrentJobs(parseInt(getOrDefault(KEY_MAX_CONCURRENT_JOBS, "2"), 2, 1, 8));
        return s;
    }

    private String getOrDefault(String key, String defaultValue) {
        String val = sysConfigService.getConfigValue(key);
        if (val == null || val.trim().isEmpty()) {
            return defaultValue;
        }
        return val.trim();
    }

    private int parseInt(String raw, int fallback, int min, int max) {
        try {
            int parsed = Integer.parseInt(raw.trim());
            return Math.max(min, Math.min(max, parsed));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
