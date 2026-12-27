package com.card.learn.module.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;

/**
 * 知识图谱边实体服务（供跨模块只读/审核访问，避免直接注入 Mapper）
 */
public interface IBizKnowledgeEdgeService extends IService<BizKnowledgeEdge> {
}
