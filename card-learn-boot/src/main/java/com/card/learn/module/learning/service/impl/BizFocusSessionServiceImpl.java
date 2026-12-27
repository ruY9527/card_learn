package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.module.learning.mapper.BizFocusSessionMapper;
import com.card.learn.module.learning.model.entity.BizFocusSession;
import com.card.learn.module.learning.service.IBizFocusSessionService;
import org.springframework.stereotype.Service;

/**
 * 专注会话实体服务实现
 */
@Service
public class BizFocusSessionServiceImpl extends ServiceImpl<BizFocusSessionMapper, BizFocusSession>
        implements IBizFocusSessionService {
}
