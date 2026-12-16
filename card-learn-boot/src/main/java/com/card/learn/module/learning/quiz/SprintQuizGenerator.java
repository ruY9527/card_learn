package com.card.learn.module.learning.quiz;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.QuizMode;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.model.entity.BizCard;
import com.card.learn.module.learning.model.entity.BizQuizSession;
import com.card.learn.module.learning.model.vo.ChapterAccuracyVO;
import com.card.learn.module.learning.model.vo.QuizReportVO;
import com.card.learn.module.learning.model.vo.QuizSlowCardVO;
import com.card.learn.module.learning.model.vo.SubjectAccuracyVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 考前冲刺组卷引擎与诊断报告计算（纯静态，便于单测）。
 */
public final class SprintQuizGenerator {

    private static final int MAX_COUNT = 30;

    private static final double WEAK_FIRST_RATIO = 0.7;

    private SprintQuizGenerator() {}

    /**
     * 按模式从候选池选题：薄弱优先 70% + 低熟练度补足；其余模式按池顺序取整。
     * 候选不足时按实际可用张数生成，池为空抛业务异常。
     */
    public static List<BizCard> generate(QuizCandidatePool pool, QuizMode mode, int requestedCount) {
        int count = requestedCount < 1 ? 1 : Math.min(requestedCount, MAX_COUNT);
        List<BizCard> result = new ArrayList<BizCard>();
        Set<Long> seen = new HashSet<Long>();
        if (mode == QuizMode.WEAK_FIRST) {
            int weakTarget = (int) Math.ceil(count * WEAK_FIRST_RATIO);
            append(result, seen, pool == null ? null : pool.getWeakCards(), weakTarget);
            append(result, seen, pool == null ? null : pool.getLowProficiencyCards(), count);
            append(result, seen, pool == null ? null : pool.getRandomCards(), count);
        } else {
            List<BizCard> source;
            if (mode == QuizMode.CHAPTER) {
                source = pool == null ? null : pool.getChapterCards();
            } else if (mode == QuizMode.DECK) {
                source = pool == null ? null : pool.getDeckCards();
            } else {
                source = pool == null ? null : pool.getRandomCards();
            }
            append(result, seen, source, count);
        }
        if (result.isEmpty()) {
            throw new BusinessException(AppMessages.QUIZ_NO_CANDIDATES);
        }
        return result;
    }

    /** 综合得分：掌握计 1 分、模糊计 0.5 分 */
    public static int calculateScore(int correct, int fuzzy, int total) {
        if (total <= 0) {
            return 0;
        }
        double score = (correct * 1.0 + fuzzy * 0.5) / total * 100;
        int rounded = (int) Math.round(score);
        return Math.max(0, Math.min(100, rounded));
    }

    /**
     * 根据会话与明细行生成诊断报告（分章节/科目正确率、最慢 Top3、错题 ID）。
     */
    public static QuizReportVO buildReport(BizQuizSession session, List<ReportRow> rows) {
        QuizReportVO report = new QuizReportVO();
        report.setSessionId(session == null ? null : session.getSessionId());
        report.setMode(session == null ? null : session.getMode());
        report.setStartTime(session == null ? null : session.getStartTime());
        report.setFinishTime(session == null ? null : session.getFinishTime());
        report.setTimeLimitSec(session == null ? null : session.getTimeLimitSec());
        report.setTotalCount(session == null || session.getTotalCount() == null ? 0 : session.getTotalCount());

        if (rows == null || rows.isEmpty()) {
            report.setScore(0);
            return report;
        }
        int answered = 0;
        int correct = 0;
        int fuzzy = 0;
        int wrong = 0;
        int timeSpent = 0;
        Map<Long, Counter> chapterCounters = new HashMap<Long, Counter>();
        Map<Long, Counter> subjectCounters = new HashMap<Long, Counter>();
        List<ReportRow> answeredRows = new ArrayList<ReportRow>();

        for (ReportRow row : rows) {
            if (row == null || row.getResultStatus() == null) {
                continue;
            }
            answered++;
            timeSpent += row.getTimeSpentSec() == null ? 0 : row.getTimeSpentSec();
            int status = row.getResultStatus();
            if (status == 2) {
                correct++;
            } else if (status == 1) {
                fuzzy++;
            } else {
                wrong++;
                report.getWrongCardIds().add(row.getCardId());
            }
            answeredRows.add(row);
            if (row.getChapterId() != null) {
                Counter c = chapterCounters.get(row.getChapterId());
                if (c == null) {
                    c = new Counter(row.getChapterName());
                    chapterCounters.put(row.getChapterId(), c);
                }
                c.record(status);
            }
            if (row.getSubjectId() != null) {
                Counter c = subjectCounters.get(row.getSubjectId());
                if (c == null) {
                    c = new Counter(row.getSubjectName());
                    subjectCounters.put(row.getSubjectId(), c);
                }
                c.record(status);
            }
        }

        report.setAnsweredCount(answered);
        report.setCorrectCount(correct);
        report.setFuzzyCount(fuzzy);
        report.setWrongCount(wrong);
        report.setTimeSpentSec(timeSpent);
        report.setScore(calculateScore(correct, fuzzy, answered));

        for (Map.Entry<Long, Counter> entry : chapterCounters.entrySet()) {
            ChapterAccuracyVO vo = new ChapterAccuracyVO();
            vo.setChapterId(entry.getKey());
            Counter c = entry.getValue();
            vo.setChapterName(c.name);
            vo.setTotal(c.total());
            vo.setCorrect(c.correct);
            vo.setAccuracy(accuracy(c.correct, c.total()));
            report.getChapterAccuracy().add(vo);
        }
        for (Map.Entry<Long, Counter> entry : subjectCounters.entrySet()) {
            SubjectAccuracyVO vo = new SubjectAccuracyVO();
            vo.setSubjectId(entry.getKey());
            Counter c = entry.getValue();
            vo.setSubjectName(c.name);
            vo.setTotal(c.total());
            vo.setCorrect(c.correct);
            vo.setAccuracy(accuracy(c.correct, c.total()));
            report.getSubjectAccuracy().add(vo);
        }

        List<ReportRow> sorted = new ArrayList<ReportRow>(answeredRows);
        Collections.sort(sorted, new Comparator<ReportRow>() {
            @Override
            public int compare(ReportRow a, ReportRow b) {
                int ta = a.getTimeSpentSec() == null ? 0 : a.getTimeSpentSec();
                int tb = b.getTimeSpentSec() == null ? 0 : b.getTimeSpentSec();
                return tb - ta;
            }
        });
        int top = Math.min(3, sorted.size());
        for (int i = 0; i < top; i++) {
            ReportRow row = sorted.get(i);
            QuizSlowCardVO vo = new QuizSlowCardVO();
            vo.setCardId(row.getCardId());
            vo.setFrontContent(row.getFrontContent());
            vo.setTimeSpentSec(row.getTimeSpentSec() == null ? 0 : row.getTimeSpentSec());
            vo.setResultStatus(row.getResultStatus());
            report.getSlowestCards().add(vo);
        }
        return report;
    }

    private static void append(List<BizCard> target, Set<Long> seen, List<BizCard> source, int limit) {
        if (source == null || target.size() >= limit) {
            return;
        }
        for (BizCard card : source) {
            if (card == null || card.getCardId() == null || !seen.add(card.getCardId())) {
                continue;
            }
            target.add(card);
            if (target.size() >= limit) {
                break;
            }
        }
    }

    private static double accuracy(int correct, int total) {
        return total == 0 ? 0.0 : Math.round(correct * 1000.0 / total) / 10.0;
    }

    /** 正确率聚合计数器 */
    private static class Counter {
        private final String name;
        private int correct;
        private int fuzzy;
        private int wrong;

        private Counter(String name) {
            this.name = name;
        }

        private void record(int status) {
            if (status == 2) {
                correct++;
            } else if (status == 1) {
                fuzzy++;
            } else {
                wrong++;
            }
        }

        private int total() {
            return correct + fuzzy + wrong;
        }
    }
}
