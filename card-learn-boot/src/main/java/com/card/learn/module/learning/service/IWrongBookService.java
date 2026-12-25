package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.vo.WrongBookExportVO;
import com.card.learn.module.learning.model.vo.WrongBookSummaryVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;
import com.card.learn.module.learning.model.vo.WrongWeeklyDigestVO;

import java.util.List;

/**
 * 自动错题本服务
 */
public interface IWrongBookService {

    WrongBookSummaryVO summary(Long userId);

    Page<WrongCardVO> list(Long userId, Long subjectId, Long chapterId, String sortBy,
                           Integer pageNum, Integer pageSize);

    /** 手动移出错题本：清除弱点标记并重置连续失败数 */
    void dismiss(Long userId, Long cardId);

    /** 近 7 天个人错题复盘周报（v3.2） */
    WrongWeeklyDigestVO weeklyDigest(Long userId);

    /** 批量移出错题本（v3.8，单次上限 100、幂等去重） */
    int batchDismiss(Long userId, List<Long> cardIds);

    /** 导出当前用户错题本 Markdown 复盘清单（v3.8） */
    WrongBookExportVO exportMarkdown(Long userId, Long subjectId);
}
