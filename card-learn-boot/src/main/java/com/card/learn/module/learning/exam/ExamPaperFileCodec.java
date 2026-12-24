package com.card.learn.module.learning.exam;

import com.card.learn.common.constant.QuestionType;
import com.card.learn.module.learning.model.dto.ExamQuestionSaveDTO;
import com.card.learn.module.learning.model.vo.ExamPaperImportPreviewVO;
import com.card.learn.module.learning.model.vo.ExamPaperVO;
import com.card.learn.module.learning.model.vo.ExamQuestionVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 真题试卷 JSON / 结构化 Markdown 双向解析与导出纯组件（v3.1）
 * <p>只做编解码与逐题校验，不访问数据库、不写外部状态，便于单元测试与复用。</p>
 */
@Component
@RequiredArgsConstructor
public class ExamPaperFileCodec {

    private static final Pattern META_PATTERN = Pattern.compile("<!--\\s*paper-meta:\\s*(\\{.*?\\})\\s*-->");
    private static final Pattern TITLE_PATTERN = Pattern.compile("^#\\s+(.+)$");
    private static final Pattern QUESTION_HEAD = Pattern.compile(
            "^##\\s+(\\d+)\\.\\s*\\[([^\\]]+)\\]\\s*(?:\\((\\d+(?:\\.\\d+)?)\\s*分\\))?\\s*(?:\\[难度:(\\d)\\])?");
    private static final Pattern OPTION_LINE = Pattern.compile("^([A-Z])\\.\\s*(.*)$");
    private static final Pattern ANSWER_LINE = Pattern.compile("^答案[：:]\\s*(.*)$");
    private static final Pattern ANALYSIS_LINE = Pattern.compile("^解析[：:]\\s*(.*)$");

    private static final String FORMAT_JSON = "JSON";
    private static final String FORMAT_MARKDOWN = "MARKDOWN";

    private final ObjectMapper objectMapper;

    /** 解析试卷文本，返回元信息、逐题校验通过的题目和逐题错误明细 */
    public ParsedPaper parse(String content, String requestedFormat) {
        ParsedPaper result = new ParsedPaper();
        if (content == null || content.trim().isEmpty()) {
            result.getErrors().add(error(0, "content", "导入内容不能为空"));
            return result;
        }
        String format = detectFormat(content, requestedFormat);
        result.setDetectedFormat(format);
        if (FORMAT_JSON.equals(format)) {
            parseJson(content, result);
        } else {
            parseMarkdown(content, result);
        }
        validateQuestions(result);
        return result;
    }

    /** 导出 JSON 试卷包（可被 parse 无损往返） */
    public String exportJson(ExamPaperVO paper, List<ExamQuestionVO> questions) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("title", safe(paper.getTitle()));
        putNullable(root, "subjectId", paper.getSubjectId());
        putNullable(root, "examYear", paper.getExamYear());
        root.put("paperType", safe(paper.getPaperType()));
        putNullable(root, "durationMinutes", paper.getDurationMinutes());
        root.put("status", safe(paper.getStatus()));
        ArrayNode arr = root.putArray("questions");
        for (ExamQuestionVO q : questions) {
            ObjectNode node = arr.addObject();
            putNullable(node, "questionNo", q.getQuestionNo());
            node.put("questionType", safe(q.getQuestionType()));
            node.put("stem", safe(q.getStem()));
            if (q.getOptionsJson() != null) {
                node.put("optionsJson", q.getOptionsJson());
            }
            node.put("answer", safe(q.getAnswer()));
            if (q.getAnalysis() != null) {
                node.put("analysis", q.getAnalysis());
            }
            if (q.getScore() != null) {
                node.put("score", q.getScore().toPlainString());
            }
            putNullable(node, "difficultyLevel", q.getDifficultyLevel());
        }
        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
    }

    /** 导出结构化 Markdown 真题（可被 parse 无损往返） */
    public String exportMarkdown(ExamPaperVO paper, List<ExamQuestionVO> questions) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(safe(paper.getTitle())).append("\n\n");
        ObjectNode meta = objectMapper.createObjectNode();
        meta.put("title", safe(paper.getTitle()));
        putNullable(meta, "subjectId", paper.getSubjectId());
        putNullable(meta, "examYear", paper.getExamYear());
        meta.put("paperType", safe(paper.getPaperType()));
        putNullable(meta, "durationMinutes", paper.getDurationMinutes());
        meta.put("status", safe(paper.getStatus()));
        sb.append("<!-- paper-meta: ").append(objectMapper.writeValueAsString(meta)).append(" -->\n");

        int idx = 0;
        for (ExamQuestionVO q : questions) {
            idx++;
            String type = normalizeType(q.getQuestionType());
            sb.append("\n## ").append(q.getQuestionNo() == null ? idx : q.getQuestionNo())
                    .append(". [").append(type).append("]");
            if (q.getScore() != null) {
                sb.append(" (").append(plainScore(q.getScore())).append("分)");
            }
            if (q.getDifficultyLevel() != null) {
                sb.append(" [难度:").append(q.getDifficultyLevel()).append("]");
            }
            sb.append("\n").append(safe(q.getStem())).append("\n");
            if (!"ESSAY".equals(type) && q.getOptionsJson() != null && !q.getOptionsJson().trim().isEmpty()) {
                JsonNode options = objectMapper.readTree(q.getOptionsJson());
                if (options != null && options.isArray()) {
                    for (JsonNode option : options) {
                        String key = option.path("key").asText("");
                        String text = option.path("text").asText("");
                        if (!key.isEmpty()) {
                            sb.append(key).append(". ").append(text).append("\n");
                        }
                    }
                }
            }
            sb.append("答案：").append(safe(q.getAnswer())).append("\n");
            if (q.getAnalysis() != null && !q.getAnalysis().trim().isEmpty()) {
                sb.append("解析：").append(q.getAnalysis()).append("\n");
            }
        }
        return sb.toString();
    }

    private String detectFormat(String content, String requestedFormat) {
        if (requestedFormat != null && !requestedFormat.trim().isEmpty()) {
            String upper = requestedFormat.trim().toUpperCase();
            if ("AUTO".equals(upper)) {
                return content.trim().startsWith("{") || content.trim().startsWith("[") ? FORMAT_JSON : FORMAT_MARKDOWN;
            }
            if (FORMAT_JSON.equals(upper) || FORMAT_MARKDOWN.equals(upper)) {
                return upper;
            }
        }
        return content.trim().startsWith("{") || content.trim().startsWith("[") ? FORMAT_JSON : FORMAT_MARKDOWN;
    }

    private void parseJson(String content, ParsedPaper result) {
        JsonNode root;
        try {
            root = objectMapper.readTree(content);
        } catch (Exception e) {
            result.getErrors().add(error(0, "content", "JSON 解析失败: " + e.getMessage()));
            return;
        }
        if (root == null || !root.isObject()) {
            result.getErrors().add(error(0, "content", "JSON 试卷包根节点必须为对象"));
            return;
        }
        ExamPaperImportPreviewVO.PaperMeta meta = result.getMeta();
        meta.setTitle(text(root, "title"));
        meta.setSubjectId(longVal(root, "subjectId"));
        meta.setExamYear(intVal(root, "examYear"));
        meta.setPaperType(text(root, "paperType"));
        meta.setDurationMinutes(intVal(root, "durationMinutes"));
        meta.setStatus(text(root, "status"));

        JsonNode questions = root.get("questions");
        if (questions == null || !questions.isArray()) {
            result.getErrors().add(error(0, "questions", "JSON 试卷包缺少 questions 数组"));
            return;
        }
        for (int i = 0; i < questions.size(); i++) {
            JsonNode node = questions.get(i);
            int no = i + 1;
            if (node == null || !node.isObject()) {
                result.getErrors().add(error(no, "question", "题目节点必须为对象"));
                continue;
            }
            ExamQuestionSaveDTO dto = new ExamQuestionSaveDTO();
            dto.setQuestionNo(intVal(node, "questionNo") == null ? no : intVal(node, "questionNo"));
            dto.setQuestionType(text(node, "questionType"));
            dto.setStem(text(node, "stem"));
            dto.setAnswer(text(node, "answer"));
            dto.setAnalysis(text(node, "analysis"));
            dto.setDifficultyLevel(intVal(node, "difficultyLevel"));
            if (node.get("score") != null && !node.get("score").isNull()) {
                try {
                    dto.setScore(node.get("score").isNumber()
                            ? node.get("score").decimalValue()
                            : new BigDecimal(node.get("score").asText()));
                } catch (NumberFormatException ignored) {
                    result.getErrors().add(error(no, "score", "分值不是合法数字"));
                }
            }
            String optionsJson = text(node, "optionsJson");
            if (optionsJson == null && node.get("options") != null && node.get("options").isArray()) {
                try {
                    optionsJson = objectMapper.writeValueAsString(node.get("options"));
                } catch (Exception ignored) {
                    optionsJson = null;
                }
            }
            dto.setOptionsJson(optionsJson);
            result.getQuestions().add(dto);
        }
        result.setTotalCount(questions.size());
    }

    private void parseMarkdown(String content, ParsedPaper result) {
        String[] lines = content.split("\\r?\\n");
        ExamPaperImportPreviewVO.PaperMeta meta = result.getMeta();
        for (String line : lines) {
            Matcher metaMatcher = META_PATTERN.matcher(line.trim());
            if (metaMatcher.find()) {
                try {
                    JsonNode node = objectMapper.readTree(metaMatcher.group(1));
                    meta.setTitle(text(node, "title"));
                    meta.setSubjectId(longVal(node, "subjectId"));
                    meta.setExamYear(intVal(node, "examYear"));
                    meta.setPaperType(text(node, "paperType"));
                    meta.setDurationMinutes(intVal(node, "durationMinutes"));
                    meta.setStatus(text(node, "status"));
                } catch (Exception ignored) {
                    // 元信息损坏不影响题目解析
                }
                continue;
            }
            if (meta.getTitle() == null) {
                Matcher titleMatcher = TITLE_PATTERN.matcher(line.trim());
                if (titleMatcher.find()) {
                    meta.setTitle(titleMatcher.group(1).trim());
                }
            }
        }

        MarkdownBlock current = null;
        List<MarkdownBlock> blocks = new ArrayList<MarkdownBlock>();
        for (String line : lines) {
            Matcher head = QUESTION_HEAD.matcher(line.trim());
            if (head.find()) {
                current = new MarkdownBlock();
                current.questionNo = Integer.parseInt(head.group(1));
                current.questionType = head.group(2);
                current.score = head.group(3);
                current.difficulty = head.group(4);
                blocks.add(current);
                continue;
            }
            if (current == null) {
                continue;
            }
            String trimmed = line.trim();
            Matcher option = OPTION_LINE.matcher(trimmed);
            Matcher answer = ANSWER_LINE.matcher(trimmed);
            Matcher analysis = ANALYSIS_LINE.matcher(trimmed);
            if (answer.find()) {
                current.answer = answer.group(1).trim();
                current.section = "ANSWER";
            } else if (analysis.find()) {
                current.analysis = analysis.group(1).trim();
                current.section = "ANALYSIS";
            } else if (option.find() && !"ANALYSIS".equals(current.section)) {
                current.options.put(option.group(1), option.group(2).trim());
                current.section = "OPTIONS";
            } else if (!trimmed.isEmpty()) {
                if ("ANALYSIS".equals(current.section)) {
                    current.analysis = current.analysis.isEmpty() ? trimmed : current.analysis + "\n" + trimmed;
                } else if (!"OPTIONS".equals(current.section) && !"ANSWER".equals(current.section)) {
                    current.stem = current.stem.isEmpty() ? trimmed : current.stem + "\n" + trimmed;
                }
            }
        }

        for (MarkdownBlock block : blocks) {
            ExamQuestionSaveDTO dto = new ExamQuestionSaveDTO();
            dto.setQuestionNo(block.questionNo);
            dto.setQuestionType(block.questionType);
            dto.setStem(block.stem);
            dto.setAnswer(block.answer);
            dto.setAnalysis(block.analysis.isEmpty() ? null : block.analysis);
            if (block.difficulty != null) {
                dto.setDifficultyLevel(Integer.parseInt(block.difficulty));
            }
            if (block.score != null) {
                try {
                    dto.setScore(new BigDecimal(block.score));
                } catch (NumberFormatException ignored) {
                    result.getErrors().add(error(block.questionNo, "score", "分值不是合法数字"));
                }
            }
            if (block.options.size() > 0) {
                ArrayNode arr = objectMapper.createArrayNode();
                for (Map.Entry<String, String> entry : block.options.entrySet()) {
                    ObjectNode item = arr.addObject();
                    item.put("key", entry.getKey());
                    item.put("text", entry.getValue());
                }
                try {
                    dto.setOptionsJson(objectMapper.writeValueAsString(arr));
                } catch (Exception ignored) {
                    dto.setOptionsJson(null);
                }
            }
            result.getQuestions().add(dto);
        }
        result.setTotalCount(blocks.size());
    }

    private void validateQuestions(ParsedPaper result) {
        List<ExamQuestionSaveDTO> valid = new ArrayList<ExamQuestionSaveDTO>();
        int no = 0;
        for (ExamQuestionSaveDTO dto : result.getQuestions()) {
            no++;
            int qNo = dto.getQuestionNo() == null ? no : dto.getQuestionNo();
            String type = normalizeType(dto.getQuestionType());
            boolean ok = true;
            if (dto.getQuestionType() == null || !isSupportedType(dto.getQuestionType())) {
                result.getErrors().add(error(qNo, "questionType", "题型仅支持 SINGLE / MULTIPLE / ESSAY"));
                ok = false;
            }
            if (dto.getStem() == null || dto.getStem().trim().isEmpty()) {
                result.getErrors().add(error(qNo, "stem", "题干不能为空"));
                ok = false;
            }
            if (dto.getAnswer() == null || dto.getAnswer().trim().isEmpty()) {
                result.getErrors().add(error(qNo, "answer", "标准答案不能为空"));
                ok = false;
            }
            if (ok && !"ESSAY".equals(type)) {
                String optionError = validateOptions(dto.getOptionsJson(), dto.getAnswer().trim().toUpperCase(), type);
                if (optionError != null) {
                    result.getErrors().add(error(qNo, "optionsJson", optionError));
                    ok = false;
                }
            }
            if (ok) {
                dto.setQuestionType(type);
                dto.setStem(dto.getStem().trim());
                dto.setAnswer(dto.getAnswer().trim());
                valid.add(dto);
            }
        }
        result.setQuestions(valid);
    }

    private String validateOptions(String optionsJson, String answer, String type) {
        if (optionsJson == null || optionsJson.trim().isEmpty()) {
            return "客观题选项不能为空";
        }
        JsonNode options;
        try {
            options = objectMapper.readTree(optionsJson);
        } catch (Exception e) {
            return "选项 JSON 解析失败";
        }
        if (options == null || !options.isArray() || options.size() < 2) {
            return "客观题至少需要 2 个选项";
        }
        Map<String, Boolean> keys = new LinkedHashMap<String, Boolean>();
        for (JsonNode option : options) {
            String key = option.path("key").asText("").trim().toUpperCase();
            String text = option.path("text").asText("").trim();
            if (key.isEmpty() || text.isEmpty()) {
                return "选项 key 与 text 均不能为空";
            }
            keys.put(key, Boolean.TRUE);
        }
        if ("SINGLE".equals(type) && answer.length() != 1) {
            return "单选题答案必须为单个选项字母";
        }
        for (int i = 0; i < answer.length(); i++) {
            String letter = String.valueOf(answer.charAt(i));
            if (!keys.containsKey(letter)) {
                return "答案选项 " + letter + " 不存在于选项列表中";
            }
        }
        return null;
    }

    private boolean isSupportedType(String raw) {
        String upper = raw.trim().toUpperCase();
        return "SINGLE".equals(upper) || "MULTIPLE".equals(upper) || "ESSAY".equals(upper);
    }

    private String normalizeType(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "";
        }
        return QuestionType.fromCode(raw).getCode();
    }

    private ExamPaperImportPreviewVO.RowError error(int no, String field, String message) {
        ExamPaperImportPreviewVO.RowError err = new ExamPaperImportPreviewVO.RowError();
        err.setQuestionNo(no);
        err.setField(field);
        err.setMessage(message);
        return err;
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private Long longVal(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? null : value.asLong();
    }

    private Integer intVal(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || value.isNull() ? null : value.asInt();
    }

    private void putNullable(ObjectNode node, String field, Number value) {
        if (value != null) {
            node.put(field, value.longValue());
        }
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String plainScore(BigDecimal score) {
        return score.toPlainString();
    }

    @Data
    public static class ParsedPaper {
        private String detectedFormat;
        private final ExamPaperImportPreviewVO.PaperMeta meta = new ExamPaperImportPreviewVO.PaperMeta();
        private List<ExamQuestionSaveDTO> questions = new ArrayList<ExamQuestionSaveDTO>();
        private final List<ExamPaperImportPreviewVO.RowError> errors = new ArrayList<ExamPaperImportPreviewVO.RowError>();
        private int totalCount;
    }

    private static class MarkdownBlock {
        private int questionNo;
        private String questionType;
        private String score;
        private String difficulty;
        private String stem = "";
        private String answer = "";
        private String analysis = "";
        private String section = "STEM";
        private final Map<String, String> options = new LinkedHashMap<String, String>();
    }
}
