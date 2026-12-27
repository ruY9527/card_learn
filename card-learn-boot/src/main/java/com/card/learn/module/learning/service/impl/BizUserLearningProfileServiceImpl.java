package com.card.learn.module.learning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.module.learning.mapper.BizUserLearningProfileMapper;
import com.card.learn.module.learning.model.entity.BizUserLearningProfile;
import com.card.learn.module.learning.service.IBizUserLearningProfileService;
import org.springframework.stereotype.Service;

/**
 * 用户学习画像实体服务实现
 */
@Service
public class BizUserLearningProfileServiceImpl
        extends ServiceImpl<BizUserLearningProfileMapper, BizUserLearningProfile>
        implements IBizUserLearningProfileService {
}
