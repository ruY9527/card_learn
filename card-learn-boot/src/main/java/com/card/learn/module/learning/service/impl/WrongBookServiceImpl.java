package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.content.util.ClozeSyntaxUtil;
import com.card.learn.module.learning.mapper.WrongBookMapper;
import com.card.learn.module.learning.model.vo.SubjectWrongCountVO;
import com.card.learn.module.learning.model.vo.WrongBookExportVO;
import com.card.learn.module.learning.model.vo.WrongBookSummaryVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.model.vo.WrongWeeklyDigestVO;
import com.card.learn.module.learning.service.IWeakPointService;
import com.card.learn.module.learning.service.IWrongBookService;
import com.card.learn.module.learning.wrongbook.WrongBookBatchSupport;
import com.card.learn.module.learning.wrongbook.WrongWeeklyDigestBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 自动错题本服务实现：动态归集，掌握后自动移出。
 */
@Service
@RequiredArgsConstructor
public class WrongBookServiceImpl implements IWrongBookService {

    private final WrongBookMapper wrongBookMapper;

    private final IWeakPointService weakPointService;

    private final WrongBookBatchSupport wrongBookBatchSupport;

    @Override
    public WrongBookSummaryVO summary(Long userId) {
        requireUser(userId);
        WrongBookSummaryVO vo = new WrongBookSummaryVO();
        vo.setTotalCount(wrongBookMapper.countWrongCards(userId));
        vo.setTodayDismissed(wrongBookMapper.countDismissedToday(userId));
        vo.setSubjectCounts(wrongBookMapper.selectSubjectCounts(userId));
        return vo;
    }

    @Override
    public Page<WrongCardVO> list(Long userId, Long subjectId, Long chapterId, String sortBy,
                                  Integer pageNum, Integer pageSize) {
        requireUser(userId);
        Page<WrongCardVO> page = new Page<WrongCardVO>(pageNum == null ? 1 : pageNum,
                pageSize == null ? 20 : Math.min(pageSize, 200));
        Page<WrongCardVO> result = wrongBookMapper.selectWrongCards(page, userId, subjectId, chapterId,
                "recent".equals(sortBy) ? "recent" : "failStreak");
        if (result != null && result.getRecords() != null) {
            for (WrongCardVO card : result.getRecords()) {
                card.setClozeCount(ClozeSyntaxUtil.countBlanks(card.getFrontContent()));
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dismiss(Long userId, Long cardId) {
        requireUser(userId);
        if (cardId == null) {
            throw new BusinessException("卡片ID不能为空");
        }
        // status=2 会删除 active 薄弱点；随后重置连续失败并标记掌握，形成“错题清零”反馈
        weakPointService.recordWeakPoint(userId, cardId, 2);
        wrongBookMapper.resetFailStreak(userId, cardId);
    }

    @Override
    public WrongWeeklyDigestVO weeklyDigest(Long userId) {
        requireUser(userId);
        Page<WrongCardVO> page = wrongBookMapper.selectWrongCards(
                new Page<WrongCardVO>(1, 500), userId, null, null, "recent");
        List<WrongCardVO> cards = page == null ? null : page.getRecords();
        List<SubjectWrongCountVO> subjectCounts = wrongBookMapper.selectSubjectCounts(userId);
        return WrongWeeklyDigestBuilder.build(cards, subjectCounts, LocalDate.now());
    }

    @Override
    public int batchDismiss(Long userId, List<Long> cardIds) {
        return wrongBookBatchSupport.batchDismiss(userId, cardIds);
    }

    @Override
    public WrongBookExportVO exportMarkdown(Long userId, Long subjectId) {
        return wrongBookBatchSupport.exportMarkdown(userId, subjectId);
    }

    private void requireUser(Long userId) {
        com.card.learn.common.util.Preconditions.requireUser(userId);
    }
}
