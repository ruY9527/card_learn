package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.entity.BizCardResource;
import com.card.learn.module.content.model.vo.CardResourceVO;
import com.card.learn.module.content.model.vo.UrlPreviewVO;

import java.util.List;
import java.util.Map;

/**
 * 卡片扩展资料服务接口（v6.7）
 */
public interface IBizCardResourceService extends IService<BizCardResource> {

    /**
     * 查询指定卡片对当前用户可见的扩展资料（全部 PUBLIC + 当前用户 PRIVATE）
     */
    List<CardResourceVO> listVisibleResources(Long cardId, Long userId, boolean isAdmin);

    /**
     * 批量查询多张卡片的公共扩展资料（供导出、巡检与跨模块安全调用）
     */
    Map<Long, List<BizCardResource>> mapPublicResourcesByCardIds(List<Long> cardIds);

    /**
     * 查询指定卡片可见的原始实体列表（供 AI 模块 RAG 与缓存哈希使用，避免跨模块注入 Mapper）
     */
    List<BizCardResource> listVisibleEntities(Long cardId, Long userId);

    /**
     * 新增卡片扩展资料
     */
    CardResourceVO addResource(Long cardId, CardResourceDTO dto, Long userId, boolean isAdmin);

    /**
     * 更新卡片扩展资料
     */
    CardResourceVO updateResource(Long resourceId, CardResourceDTO dto, Long userId, boolean isAdmin);

    /**
     * 删除卡片扩展资料
     */
    void deleteResource(Long resourceId, Long userId, boolean isAdmin);

    /**
     * 安全探测 URL 并返回自动识别的标题、类型、平台、时间戳与摘要预览
     */
    UrlPreviewVO previewUrl(String url);

    /**
     * 刷新指定资料的摘要与连通性状态
     */
    CardResourceVO refreshSummary(Long resourceId, Long userId, boolean isAdmin);

    /**
     * 批量为卡片挂载公共扩展资料（供 AI 抽卡入库、批量导入与重复卡合并使用）
     */
    void attachResourcesBatch(Long cardId, List<CardResourceDTO> resources, Long operatorId);

    /**
     * 将冗余卡片的扩展资料合并到目标保留卡片（按 URL 去重）
     */
    void migrateResourcesToCard(Long keepCardId, List<Long> removeCardIds);

    /**
     * 查询已失效（BROKEN）的扩展资料（按科目过滤）
     */
    List<BizCardResource> listBrokenResourcesByCardIds(List<Long> cardIds);

    /**
     * 批量探测指定卡片集合下扩展资料的外链连通性
     */
    Map<String, Object> checkLinksForCardIds(List<Long> cardIds, int maxCheckCount);
}
