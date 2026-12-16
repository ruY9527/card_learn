package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.vo.WrongBookSummaryVO;
import com.card.learn.module.learning.model.vo.WrongCardVO;

/**
 * 自动错题本服务
 */
public interface IWrongBookService {

    WrongBookSummaryVO summary(Long userId);

    Page<WrongCardVO> list(Long userId, Long subjectId, Long chapterId, String sortBy,
                           Integer pageNum, Integer pageSize);

    /** 手动移出错题本：清除弱点标记并重置连续失败数 */
    void dismiss(Long userId, Long cardId);
}
