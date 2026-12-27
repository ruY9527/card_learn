package com.card.learn.module.learning.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.learning.model.entity.BizFocusSession;

/**
 * 专注会话实体服务（供跨模块只读访问，避免直接注入 Mapper）
 */
public interface IBizFocusSessionService extends IService<BizFocusSession> {
}
