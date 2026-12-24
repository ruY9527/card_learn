package com.card.learn.module.learning;

import com.card.learn.module.learning.exam.ExamPaperFileCodec;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.model.vo.ExamPaperImportPreviewVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamQuestionVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v3.1 真题试卷 JSON / Markdown 编解码与逐题校验单测
 */
class ExamPaperFileCodecTest {

    private final ExamPaperFileCodec codec = new ExamPaperFileCodec(new ObjectMapper());

    @Test
    void parsesJsonPaperPackageWithMetaAndQuestions() {
        String json = "{"
                + "\"title\":\"2024 年 408 真题\","
                + "\"subjectId\":1,\"examYear\":2024,\"paperType\":\"REAL_EXAM\",\"durationMinutes\":180,"
                + "\"questions\":["
                + "{\"questionNo\":1,\"questionType\":\"SINGLE\",\"stem\":\"TCP/IP 可靠传输层？\","
                + "\"optionsJson\":\"[{\\\"key\\\":\\\"A\\\",\\\"text\\\":\\\"网络层\\\"},{\\\"key\\\":\\\"B\\\",\\\"text\\\":\\\"传输层\\\"}]\","
                + "\"answer\":\"B\",\"analysis\":\"传输层提供端到端服务\",\"score\":2,\"difficultyLevel\":2},"
                + "{\"questionNo\":2,\"questionType\":\"ESSAY\",\"stem\":\"简述进程与线程区别\","
                + "\"answer\":\"资源分配与调度单位不同\",\"score\":10}"
                + "]}";
        ExamPaperFileCodec.ParsedPaper parsed = codec.parse(json, "AUTO");
        assertEquals("JSON", parsed.getDetectedFormat());
        assertEquals("2024 年 408 真题", parsed.getMeta().getTitle());
        assertEquals(2024, parsed.getMeta().getExamYear());
        assertEquals(2, parsed.getQuestions().size());
        assertTrue(parsed.getErrors().isEmpty());
        assertEquals("SINGLE", parsed.getQuestions().get(0).getQuestionType());
        assertEquals("B", parsed.getQuestions().get(0).getAnswer());
        assertEquals("ESSAY", parsed.getQuestions().get(1).getQuestionType());
    }

    @Test
    void parsesStructuredMarkdownExam() {
        String md = "# 2023 真题\n\n"
                + "<!-- paper-meta: {\"title\":\"2023 真题\",\"examYear\":2023,\"durationMinutes\":180} -->\n\n"
                + "## 1. [SINGLE] (2分) [难度:3]\n"
                + "下列哪个是栈的特性？\n"
                + "A. 先进先出\n"
                + "B. 后进先出\n"
                + "C. 随机访问\n"
                + "D. 双向遍历\n"
                + "答案：B\n"
                + "解析：栈为后进先出结构。\n\n"
                + "## 2. [MULTIPLE] (4分)\n"
                + "以下哪些属于操作系统功能？\n"
                + "A. 进程管理\n"
                + "B. 内存管理\n"
                + "C. 文件管理\n"
                + "D. 编译优化\n"
                + "答案：ABC\n"
                + "解析：编译优化属于编译器职责。";
        ExamPaperFileCodec.ParsedPaper parsed = codec.parse(md, "AUTO");
        assertEquals("MARKDOWN", parsed.getDetectedFormat());
        assertEquals("2023 真题", parsed.getMeta().getTitle());
        assertEquals(2023, parsed.getMeta().getExamYear());
        assertEquals(2, parsed.getQuestions().size());
        assertTrue(parsed.getErrors().isEmpty());
        ExamQuestionSaveDTO q1 = parsed.getQuestions().get(0);
        assertEquals("B", q1.getAnswer());
        assertEquals(new BigDecimal("2"), q1.getScore());
        assertEquals(3, q1.getDifficultyLevel());
        assertTrue(q1.getOptionsJson().contains("后进先出"));
        assertEquals("栈为后进先出结构。", q1.getAnalysis());
        assertEquals("ABC", parsed.getQuestions().get(1).getAnswer());
    }

    @Test
    void rejectsMissingAnswerInvalidTypeAndBrokenOptions() {
        String md = "## 1. [SINGLE] (2分)\n"
                + "缺答案题\n"
                + "A. 甲\nB. 乙\n"
                + "## 2. [TRUE_FALSE] (2分)\n"
                + "非法题型题\n"
                + "答案：A\n"
                + "## 3. [SINGLE] (2分)\n"
                + "答案不在选项中\n"
                + "A. 甲\nB. 乙\n"
                + "答案：D\n";
        ExamPaperFileCodec.ParsedPaper parsed = codec.parse(md, "MARKDOWN");
        assertEquals(3, parsed.getErrors().size());
        assertEquals(1, parsed.getErrors().get(0).getQuestionNo());
        assertEquals("answer", parsed.getErrors().get(0).getField());
        assertEquals(2, parsed.getErrors().get(1).getQuestionNo());
        assertEquals("questionType", parsed.getErrors().get(1).getField());
        assertEquals(3, parsed.getErrors().get(2).getQuestionNo());
        assertEquals("optionsJson", parsed.getErrors().get(2).getField());
        assertTrue(parsed.getQuestions().isEmpty());
    }

    @Test
    void jsonExportThenImportRoundTripIsLossless() throws Exception {
        List<ExamQuestionVO> questions = sampleQuestions();
        String json = codec.exportJson(samplePaper(), questions);
        ExamPaperFileCodec.ParsedPaper parsed = codec.parse(json, "JSON");
        assertEquals("JSON", parsed.getDetectedFormat());
        assertTrue(parsed.getErrors().isEmpty());
        assertEquals(2, parsed.getQuestions().size());
        assertEquals("2024 统考真题", parsed.getMeta().getTitle());
        assertEquals(2024, parsed.getMeta().getExamYear());
        assertEquals(180, parsed.getMeta().getDurationMinutes());
        assertEquals(questions.get(0).getStem(), parsed.getQuestions().get(0).getStem());
        assertEquals(questions.get(0).getOptionsJson(), parsed.getQuestions().get(0).getOptionsJson());
        assertEquals(questions.get(0).getAnswer(), parsed.getQuestions().get(0).getAnswer());
        assertEquals(questions.get(0).getAnalysis(), parsed.getQuestions().get(0).getAnalysis());
        assertEquals(questions.get(0).getScore(), parsed.getQuestions().get(0).getScore());
        assertEquals(questions.get(1).getStem(), parsed.getQuestions().get(1).getStem());
    }

    @Test
    void markdownExportThenImportRoundTripIsLossless() throws Exception {
        List<ExamQuestionVO> questions = sampleQuestions();
        String md = codec.exportMarkdown(samplePaper(), questions);
        ExamPaperFileCodec.ParsedPaper parsed = codec.parse(md, "MARKDOWN");
        assertEquals("MARKDOWN", parsed.getDetectedFormat());
        assertTrue(parsed.getErrors().isEmpty());
        assertEquals(2, parsed.getQuestions().size());
        assertEquals("2024 统考真题", parsed.getMeta().getTitle());
        assertEquals("REAL_EXAM", parsed.getMeta().getPaperType());
        assertEquals(questions.get(0).getStem(), parsed.getQuestions().get(0).getStem());
        assertEquals(questions.get(0).getAnswer(), parsed.getQuestions().get(0).getAnswer());
        assertEquals(questions.get(0).getAnalysis(), parsed.getQuestions().get(0).getAnalysis());
        assertEquals(questions.get(0).getScore(), parsed.getQuestions().get(0).getScore());
        assertEquals(2, parsed.getQuestions().get(0).getDifficultyLevel());
        assertEquals(questions.get(1).getAnswer(), parsed.getQuestions().get(1).getAnswer());
        assertNull(parsed.getQuestions().get(1).getOptionsJson());
    }

    private ExamPaperVO samplePaper() {
        ExamPaperVO paper = new ExamPaperVO();
        paper.setTitle("2024 统考真题");
        paper.setSubjectId(1L);
        paper.setExamYear(2024);
        paper.setPaperType("REAL_EXAM");
        paper.setDurationMinutes(180);
        paper.setStatus("DRAFT");
        return paper;
    }

    private List<ExamQuestionVO> sampleQuestions() {
        List<ExamQuestionVO> list = new ArrayList<ExamQuestionVO>();
        ExamQuestionVO q1 = new ExamQuestionVO();
        q1.setQuestionNo(1);
        q1.setQuestionType("SINGLE");
        q1.setStem("TCP/IP 中负责端到端可靠传输的是哪一层？");
        q1.setOptionsJson("[{\"key\":\"A\",\"text\":\"网络层\"},{\"key\":\"B\",\"text\":\"传输层\"}]");
        q1.setAnswer("B");
        q1.setAnalysis("传输层提供端到端可靠字节流服务。");
        q1.setScore(new BigDecimal("2.0"));
        q1.setDifficultyLevel(2);
        list.add(q1);

        ExamQuestionVO q2 = new ExamQuestionVO();
        q2.setQuestionNo(2);
        q2.setQuestionType("ESSAY");
        q2.setStem("简述进程与线程的区别。");
        q2.setAnswer("进程是资源分配单位，线程是调度单位");
        q2.setAnalysis("从资源、调度与通信维度展开。");
        q2.setScore(new BigDecimal("10.0"));
        q2.setDifficultyLevel(4);
        list.add(q2);
        return list;
    }
}
