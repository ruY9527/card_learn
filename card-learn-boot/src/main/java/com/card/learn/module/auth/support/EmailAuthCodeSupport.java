package com.card.learn.module.auth.support;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.security.JwtUtil;
import com.card.learn.module.auth.model.vo.LoginUserInfoVO;
import com.card.learn.module.auth.model.vo.LoginVO;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

/**
 * 邮箱认证验证码、账号规范与登录态构建辅助组件（v4.1 从 EmailAuthServiceImpl 解压）
 */
@Component
@RequiredArgsConstructor
public class EmailAuthCodeSupport {

    public static final String EMAIL_FAIL_PREFIX = "email:fail:";
    private static final int EMAIL_CODE_MAX_FAIL = 5;
    private static final long EMAIL_FAIL_TTL_MINUTES = 10;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RedisTemplate<String, Object> redisTemplate;
    private final ISysUserService userService;
    private final JwtUtil jwtUtil;

    /**
     * 校验验证码并清理缓存，失败累计达到阈值时作废验证码
     */
    public void verifyAndConsumeCode(String redisKey, String codeKey, String email, String code) {
        String cached = (String) redisTemplate.opsForValue().get(redisKey);
        if (cached == null) {
            throw new BusinessException(AppMessages.CAPTCHA_EXPIRED);
        }
        String[] parts = cached.split(":");
        if (!parts[0].equals(email) || !parts[1].equals(code)) {
            recordCodeFailure(redisKey, codeKey);
            throw new BusinessException(AppMessages.CAPTCHA_WRONG);
        }
        redisTemplate.delete(redisKey);
        redisTemplate.delete(EMAIL_FAIL_PREFIX + codeKey);
    }

    /**
     * 记录邮箱验证码校验失败次数，达到阈值后作废验证码
     */
    public void recordCodeFailure(String verifyRedisKey, String codeKey) {
        String failKey = EMAIL_FAIL_PREFIX + codeKey;
        Object counter = redisTemplate.opsForValue().get(failKey);
        long fails = counter == null ? 1L : Long.parseLong(counter.toString()) + 1;
        redisTemplate.opsForValue().set(failKey, String.valueOf(fails), EMAIL_FAIL_TTL_MINUTES, TimeUnit.MINUTES);
        if (fails >= EMAIL_CODE_MAX_FAIL) {
            redisTemplate.delete(verifyRedisKey);
            redisTemplate.delete(failKey);
        }
    }

    /**
     * 生成 6 位随机验证码（SecureRandom，防止被预测）
     */
    public String generateVerifyCode() {
        int code = 100000 + SECURE_RANDOM.nextInt(900000);
        return String.valueOf(code);
    }

    /**
     * 密码校验：6-20 位，必须包含字母和数字
     */
    public boolean isValidPassword(String password) {
        if (password == null || password.length() < 6 || password.length() > 20) {
            return false;
        }
        boolean hasLetter = password.matches(".*[a-zA-Z].*");
        boolean hasDigit = password.matches(".*[0-9].*");
        return hasLetter && hasDigit;
    }

    /**
     * 根据邮箱生成唯一用户名
     */
    public String generateUsername(String email) {
        String base = email.split("@")[0];
        String cleaned = base.replaceAll("[^a-zA-Z0-9]", "");
        if (!cleaned.isEmpty() && Character.isDigit(cleaned.charAt(0))) {
            cleaned = "user" + cleaned;
        }
        if (cleaned.isEmpty()) {
            cleaned = "user" + System.currentTimeMillis() % 10000;
        }
        return ensureUniqueUsername(cleaned);
    }

    /**
     * 为已激活用户构建包含 JWT 的 LoginVO
     */
    public LoginVO buildLoginVO(SysUser user) {
        String token = jwtUtil.generateToken(user.getUsername());
        LoginUserInfoVO userInfo = new LoginUserInfoVO();
        userInfo.setUserId(user.getUserId());
        userInfo.setUsername(user.getUsername());
        userInfo.setNickname(user.getNickname());
        userInfo.setEmail(user.getEmail());
        userInfo.setAvatar(user.getAvatar());
        userInfo.setRoles(new ArrayList<String>());

        LoginVO loginVO = new LoginVO();
        loginVO.setToken(token);
        loginVO.setUser(userInfo);
        return loginVO;
    }

    private String ensureUniqueUsername(String baseUsername) {
        String username = baseUsername;
        int counter = 1;
        while (userService.existsByUsername(username)) {
            username = baseUsername + counter;
            counter++;
        }
        return username;
    }
}
