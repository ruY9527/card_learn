package com.card.learn.module.content.pipeline;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizPipelineJob;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.model.vo.PipelineJobVO;
import org.springframework.beans.BeanUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 流水线文件校验、目录清理、分档筛选与 VO 映射纯辅助类（v4.4 从 BizPipelineJobServiceImpl 解压）
 */
public final class PipelineJobFileSupport {

    private static final Set<String> ALLOWED_EXTENSIONS = new HashSet<String>(
            Arrays.asList(".pdf", ".epub", ".md", ".txt"));

    private PipelineJobFileSupport() {
    }

    public static String extractAllowedExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String ext = dot >= 0 ? fileName.substring(dot).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException("仅支持上传 .pdf / .epub / .md / .txt 文件");
        }
        return ext;
    }

    public static PipelineJobVO toJobVO(BizPipelineJob job, Map<Long, String> subjectMap) {
        PipelineJobVO vo = new PipelineJobVO();
        BeanUtils.copyProperties(job, vo);
        vo.setSubjectName(subjectMap.get(job.getSubjectId()));
        return vo;
    }

    public static List<ImportCardItem> filterSelectedCards(List<ImportCardItem> all, List<Integer> selectedIndexes) {
        if (selectedIndexes == null || selectedIndexes.isEmpty()) {
            return all;
        }
        Set<Integer> idxSet = new HashSet<Integer>(selectedIndexes);
        List<ImportCardItem> targetList = new ArrayList<ImportCardItem>();
        for (ImportCardItem item : all) {
            if (idxSet.contains(item.getIndex())) {
                targetList.add(item);
            }
        }
        return targetList;
    }

    public static void deleteRecursively(File file) {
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
