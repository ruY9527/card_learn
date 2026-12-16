package com.card.learn.module.content;

import com.card.learn.common.constant.CardIssueType;
import com.card.learn.common.constant.CardType;
import com.card.learn.common.constant.PipelineStage;
import com.card.learn.common.constant.TransferFormat;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.content.model.entity.BizPipelineJob;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.pipeline.BookPipelineRunner;
import com.card.learn.module.content.pipeline.PipelineRuntimeConfig;
import com.card.learn.module.content.quality.CardHealthScanner;
import com.card.learn.module.content.transfer.CardBatchImportSupport;
import com.card.learn.module.content.transfer.CardFileExporter;
import com.card.learn.module.content.transfer.CardFileParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v1.7 核心单元测试：
 * 1. BookPipelineRunner 安全校验、命令数组构造（无密钥）、输出 JSON 解析与脱敏
 * 2. CardBatchImportSupport 规范化指纹去重
 * 3. CardFileParser 多格式解析（JSON / Markdown 标题式 & QA 式 / Anki TSV / Cloze 自动识别）
 * 4. CardFileExporter 多格式导出（JSON / Markdown / Anki 标准头 / ZIP 打包）
 * 5. CardHealthScanner 题库健康度巡检（乱码 / LaTeX / Cloze / 重复卡 / 未归章节）
 */
class ContentPipelineAndTransferTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CardFileParser parser = new CardFileParser(objectMapper);
    private final CardFileExporter exporter = new CardFileExporter(objectMapper);

    @Test
    void pipelineRunnerRejectsInvalidSlugAndPathTraversal(@TempDir File tempDir) throws Exception {
        BookPipelineRunner.validateBookSlug("os_2026-v1");
        assertThrows(BusinessException.class, () -> BookPipelineRunner.validateBookSlug("../evil"));
        assertThrows(BusinessException.class, () -> BookPipelineRunner.validateBookSlug("a;rm -rf /"));
        assertThrows(BusinessException.class, () -> BookPipelineRunner.resolveSafeChild(tempDir, "..", "secret"));

        File safe = BookPipelineRunner.resolveSafeChild(tempDir, "os_2026", "qa_report.md");
        assertTrue(safe.getCanonicalPath().startsWith(tempDir.getCanonicalPath()));
    }

    @Test
    void pipelineRunnerBuildsSafeCommandAndExtractsMetrics() {
        PipelineRuntimeConfig.Snapshot cfg = new PipelineRuntimeConfig.Snapshot();
        cfg.setPythonBin("python3");
        cfg.setScriptDir("scripts");
        cfg.setWorkDir("scripts/work_dir");

        BizPipelineJob job = new BizPipelineJob();
        job.setBookSlug("cn_textbook");
        job.setSourceFilePath("/tmp/cn.pdf");
        job.setSubjectId(3L);
        job.setParserMode("auto");
        job.setEnableJudge(1);

        List<String> cmd = BookPipelineRunner.buildStageCommand(cfg, job, PipelineStage.VALIDATE, false);
        assertEquals("python3", cmd.get(0));
        assertTrue(cmd.contains("validate"));
        assertTrue(cmd.contains("--enable-judge"));
        for (String arg : cmd) {
            assertFalse(arg.contains("OPENAI_API_KEY"));
        }

        String stdout = "INFO start...\n=== Stage 4 质检完成 ===\n{\"passed\": 18, \"review\": 4, \"rejected\": 2}\n";
        String metrics = BookPipelineRunner.extractMetricsJson(stdout);
        assertNotNull(metrics);
        assertTrue(metrics.contains("\"passed\": 18"));

        String sanitized = BookPipelineRunner.sanitizeLogTail("err key=sk-secret123456 failed", "sk-secret123456");
        assertFalse(sanitized.contains("sk-secret123456"));
        assertTrue(sanitized.contains("***REDACTED***"));
    }

    @Test
    void fingerprintNormalizesWhitespaceAndQuestionMark() {
        String fp1 = CardBatchImportSupport.fingerprintFront("什么是   死锁？");
        String fp2 = CardBatchImportSupport.fingerprintFront("  什么是 死锁? ");
        String fp3 = CardBatchImportSupport.fingerprintFront("什么是活锁?");
        assertEquals(fp1, fp2);
        assertNotEquals(fp1, fp3);
    }

    @Test
    void parserSupportsJsonMarkdownAndAnkiWithAutoCloze() {
        String json = "[{\"frontContent\":\"TCP三次握手过程？\",\"backContent\":\"SYN, SYN-ACK, ACK\",\"tags\":[\"传输层\"]}]";
        CardFileParser.ParseResult r1 = parser.parse(json.getBytes(StandardCharsets.UTF_8), "cn.json", TransferFormat.AUTO);
        assertEquals(TransferFormat.JSON, r1.getDetectedFormat());
        assertEquals(1, r1.getItems().size());
        assertEquals(CardType.QA.getCode(), r1.getItems().get(0).getCardType());

        String md = "# 第二章 进程管理\n\n## 进程与线程的区别\n<!-- tags: OS, 进程 | difficulty: 4 -->\n进程是资源分配的基本单位，线程是调度的基本单位。\n---\n## 死锁的四个必要条件是 {{c1::互斥、占有并等待、不可抢占、循环等待}}\n经典四条件。\n";
        CardFileParser.ParseResult r2 = parser.parse(md.getBytes(StandardCharsets.UTF_8), "os.md", TransferFormat.AUTO);
        assertEquals(TransferFormat.MARKDOWN, r2.getDetectedFormat());
        assertEquals(2, r2.getItems().size());
        assertEquals("第二章 进程管理", r2.getItems().get(0).getChapterPath());
        assertEquals(CardType.CLOZE.getCode(), r2.getItems().get(1).getCardType());

        String anki = "\uFEFF#separator:tab\n#html:false\nTCP首部最小长度是 {{c1::20}} 字节\t不含选项字段\t网络 传输层\n";
        CardFileParser.ParseResult r3 = parser.parse(anki.getBytes(StandardCharsets.UTF_8), "deck.tsv", TransferFormat.AUTO);
        assertEquals(TransferFormat.ANKI_TSV, r3.getDetectedFormat());
        assertEquals(1, r3.getItems().size());
        assertEquals(CardType.CLOZE.getCode(), r3.getItems().get(0).getCardType());
        assertEquals(2, r3.getItems().get(0).getTags().size());
    }

    @Test
    void exporterProducesValidAnkiMarkdownAndZip() throws Exception {
        ImportCardItem item = new ImportCardItem();
        item.setFrontContent("快表(TLB)的作用是什么？");
        item.setBackContent("缓存最近访问的页表项，加速地址转换。");
        item.setCardType(CardType.QA.getCode());
        item.setDifficultyLevel(3);
        item.setChapterPath("第三章 内存管理");
        item.setTags(Arrays.asList("OS", "存储"));
        List<ImportCardItem> cards = new ArrayList<ImportCardItem>();
        cards.add(item);

        CardFileExporter.ExportPayload anki = exporter.export("操作系统", cards, TransferFormat.ANKI_TSV);
        String ankiText = new String(anki.getBytes(), StandardCharsets.UTF_8);
        assertTrue(ankiText.startsWith("#separator:tab\n#html:false\n#tags column:3\n"));
        assertTrue(ankiText.contains("OS 存储"));

        CardFileExporter.ExportPayload md = exporter.export("操作系统", cards, TransferFormat.MARKDOWN);
        String mdText = new String(md.getBytes(), StandardCharsets.UTF_8);
        assertTrue(mdText.contains("# 第三章 内存管理"));

        CardFileExporter.ExportPayload zip = exporter.export("操作系统", cards, TransferFormat.ZIP);
        Set<String> entryNames = new HashSet<String>();
        ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zip.getBytes()), StandardCharsets.UTF_8);
        try {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryNames.add(entry.getName());
            }
        } finally {
            zis.close();
        }
        assertTrue(entryNames.contains("cards.json"));
        assertTrue(entryNames.contains("handbook.md"));
        assertTrue(entryNames.contains("anki_import.txt"));
    }

    @Test
    void healthScannerDetectsAllKeyIssues() {
        List<BizCard> cards = new ArrayList<BizCard>();

        BizCard healthy = new BizCard();
        healthy.setCardId(1L);
        healthy.setSubjectId(1L);
        healthy.setChapterId(10L);
        healthy.setCardType("QA");
        healthy.setFrontContent("什么是虚拟内存？");
        healthy.setBackContent("通过请求分页等机制提供比物理内存更大的逻辑地址空间，满足局部性原理。");
        cards.add(healthy);

        BizCard brokenLatexAndDup1 = new BizCard();
        brokenLatexAndDup1.setCardId(2L);
        brokenLatexAndDup1.setSubjectId(1L);
        brokenLatexAndDup1.setCardType("QA");
        brokenLatexAndDup1.setFrontContent("计算时间复杂度");
        brokenLatexAndDup1.setBackContent("公式 $O(n log n) 缺少闭合符号且有足够的字符长度说明。");
        cards.add(brokenLatexAndDup1);

        BizCard dup2AndGarbled = new BizCard();
        dup2AndGarbled.setCardId(3L);
        dup2AndGarbled.setSubjectId(1L);
        dup2AndGarbled.setCardType("CLOZE");
        dup2AndGarbled.setFrontContent("计算时间复杂度");
        dup2AndGarbled.setBackContent("含乱码\uFFFD字符且没有有效挖空标记的卡片内容。");
        cards.add(dup2AndGarbled);

        CardHealthScanner.ScanSummary summary = CardHealthScanner.scan(cards);
        assertEquals(3, summary.getTotalCards());
        assertEquals(1, summary.getHealthyCards());
        assertEquals(1, summary.getIssueCounts().get(CardIssueType.BROKEN_LATEX.getCode()).intValue());
        assertEquals(1, summary.getIssueCounts().get(CardIssueType.GARBLED_TEXT.getCode()).intValue());
        assertEquals(1, summary.getIssueCounts().get(CardIssueType.INVALID_CLOZE.getCode()).intValue());
        assertEquals(2, summary.getIssueCounts().get(CardIssueType.DUPLICATE_FRONT.getCode()).intValue());
        assertEquals(2, summary.getIssueCounts().get(CardIssueType.MISSING_CHAPTER.getCode()).intValue());
    }
}
