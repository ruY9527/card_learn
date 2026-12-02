package com.card.learn.module.auth.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.auth.service.CaptchaService;
import com.card.learn.common.util.CaptchaUtil;
import com.card.learn.module.auth.model.vo.CaptchaVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 图形验证码服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CaptchaServiceImpl implements CaptchaService {

    private static final String CAPTCHA_PREFIX = "captcha:";
    private static final String CAPTCHA_FAIL_PREFIX = "captcha:fail:";
    private static final long CAPTCHA_EXPIRE_SECONDS = 120L;
    private static final int CAPTCHA_MAX_FAIL = 5;
    private static final long CAPTCHA_FAIL_TTL_MINUTES = 10L;

    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public CaptchaVO generate() {
        String code = CaptchaUtil.generateCode();
        String key = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(CAPTCHA_PREFIX + key, code, CAPTCHA_EXPIRE_SECONDS, TimeUnit.SECONDS);

        BufferedImage image = CaptchaUtil.generateImage(code);
        CaptchaVO captcha = new CaptchaVO();
        captcha.setKey(key);
        captcha.setImage("data:image/png;base64," + imageToBase64(image));
        return captcha;
    }

    @Override
    public void verify(String captchaKey, String captcha) {
        if (captchaKey == null || captcha == null) {
            throw new BusinessException(AppMessages.CAPTCHA_REQUIRED);
        }
        Object cachedObj = redisTemplate.opsForValue().get(CAPTCHA_PREFIX + captchaKey);
        if (cachedObj == null) {
            throw new BusinessException(AppMessages.CAPTCHA_EXPIRED);
        }
        if (!cachedObj.toString().equalsIgnoreCase(captcha)) {
            String failKey = CAPTCHA_FAIL_PREFIX + captchaKey;
            Object counter = redisTemplate.opsForValue().get(failKey);
            long fails = counter == null ? 1L : Long.parseLong(counter.toString()) + 1;
            redisTemplate.opsForValue().set(failKey, String.valueOf(fails), CAPTCHA_FAIL_TTL_MINUTES, TimeUnit.MINUTES);
            if (fails >= CAPTCHA_MAX_FAIL) {
                redisTemplate.delete(CAPTCHA_PREFIX + captchaKey);
                redisTemplate.delete(failKey);
            }
            throw new BusinessException(AppMessages.CAPTCHA_WRONG);
        }
        redisTemplate.delete(CAPTCHA_FAIL_PREFIX + captchaKey);
        redisTemplate.delete(CAPTCHA_PREFIX + captchaKey);
    }

    private String imageToBase64(BufferedImage image) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "png", baos);
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Exception e) {
            log.error("验证码图片转Base64失败", e);
            return "";
        }
    }
}
