package com.card.learn.module.content.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.module.content.mapper.BizKnowledgeEdgeMapper;
import com.card.learn.module.content.model.entity.BizKnowledgeEdge;
import com.card.learn.module.content.service.IBizKnowledgeEdgeService;
import org.springframework.stereotype.Service;

/**
 * 知识图谱边实体服务实现
 */
@Service
public class BizKnowledgeEdgeServiceImpl extends ServiceImpl<BizKnowledgeEdgeMapper, BizKnowledgeEdge>
        implements IBizKnowledgeEdgeService {
}
