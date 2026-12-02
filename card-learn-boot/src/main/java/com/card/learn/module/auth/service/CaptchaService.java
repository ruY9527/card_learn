package com.card.learn.module.auth.service;

import com.card.learn.module.auth.model.vo.CaptchaVO;
import com.card.learn.common.exception.BusinessException;

/**
 * 图形验证码服务
 */
public interface CaptchaService {

    /**
     * 生成图形验证码并缓存到 Redis
     */
    CaptchaVO generate();

    /**
     * 校验图形验证码（含失败计次熔断，校验失败直接抛出 BusinessException）
     */
    void verify(String captchaKey, String captcha);
}
