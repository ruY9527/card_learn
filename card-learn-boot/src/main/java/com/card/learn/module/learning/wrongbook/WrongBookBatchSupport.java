package com.card.learn.module.learning.wrongbook;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.util.Preconditions;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.vo.WrongBookExportVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.service.IWeakPointService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 错题本批量移出与 Markdown 导出支撑组件（v3.8）
 * <p>
 * 批量移出限单次最多 100 张、自动去重并单事务幂等执行；
 * 导出严格限定当前登录用户可见的错题，含题干、参考答案与连续不熟次数。
 */
@Component
@RequiredArgsConstructor
public class WrongBookBatchSupport {

    private static final int MAX_BATCH_DISMISS = 100;
    private static final int EXPORT_LIMIT = 500;

    private final WrongBookMapper wrongBookMapper;
    private final IWeakPointService weakPointService;

    @Transactional(rollbackFor = Exception.class)
    public int batchDismiss(Long userId, List<Long> cardIds) {
        Preconditions.requireUser(userId);
        if (cardIds == null || cardIds.isEmpty()) {
            return 0;
        }
        if (cardIds.size() > MAX_BATCH_DISMISS) {
            throw new BusinessException("单次最多批量移出 100 张错题");
        }
        Set<Long> distinct = new LinkedHashSet<Long>();
        for (Long cardId : cardIds) {
            if (cardId != null) {
                distinct.add(cardId);
            }
        }
        for (Long cardId : distinct) {
            // status=2 清除 active 薄弱点，随后重置连续失败数并标记掌握
            weakPointService.recordWeakPoint(userId, cardId, 2);
            wrongBookMapper.resetFailStreak(userId, cardId);
        }
        return distinct.size();
    }

    public WrongBookExportVO exportMarkdown(Long userId, Long subjectId) {
        Preconditions.requireUser(userId);
        Page<WrongCardVO> page = wrongBookMapper.selectWrongCards(
                new Page<WrongCardVO>(1, EXPORT_LIMIT), userId, subjectId, null, "failStreak");
        List<WrongCardVO> cards = page == null ? null : page.getRecords();
        int count = 0;
        if (cards != null) {
            for (WrongCardVO card : cards) {
                if (card != null) {
                    count++;
                }
            }
        }
        WrongBookExportVO vo = new WrongBookExportVO();
        vo.setFileName("wrong-book-review-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".md");
        vo.setContent(WrongBookMarkdownBuilder.build(cards, LocalDate.now()));
        vo.setMimeType("text/markdown;charset=utf-8");
        vo.setCardCount(count);
        return vo;
    }
}
