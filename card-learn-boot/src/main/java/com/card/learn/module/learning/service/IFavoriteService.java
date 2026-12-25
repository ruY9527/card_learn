package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.learning.model.dto.FavoriteToggleDTO;
import com.card.learn.module.learning.model.vo.FavoriteCardVO;
import com.card.learn.module.learning.model.vo.FavoriteCheckVO;
import com.card.learn.module.learning.model.vo.FavoriteExportVO;
import com.card.learn.module.learning.model.vo.FavoriteToggleVO;

import java.util.List;

/**
 * 用户收藏夹服务
 */
public interface IFavoriteService {

    /** 幂等切换收藏状态 */
    FavoriteToggleVO toggle(Long userId, FavoriteToggleDTO dto);

    /** 批量检查收藏状态 */
    List<FavoriteCheckVO> check(Long userId, String cardIds);

    /** 分页查询收藏夹 */
    Page<FavoriteCardVO> list(Long userId, Long subjectId, Integer pageNum, Integer pageSize);

    /** 更新本人收藏备注（v3.8，≤200 字符） */
    void updateRemark(Long userId, Long cardId, String remark);

    /** 导出当前用户收藏夹为 Markdown 复盘清单（v4.1） */
    FavoriteExportVO exportMarkdown(Long userId, Long subjectId);
}
