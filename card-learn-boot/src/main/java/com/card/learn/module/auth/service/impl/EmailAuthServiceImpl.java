package com.card.learn.module.auth.service.impl;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.module.auth.model.dto.EmailRegisterDTO;
import com.card.learn.module.auth.model.dto.ResetPasswordDTO;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.auth.service.IEmailAuthService;
import com.card.learn.infrastructure.mail.IEmailService;
import com.card.learn.module.system.service.ISysConfigService;
import com.card.learn.module.system.service.ISysUserService;
import com.card.learn.infrastructure.security.JwtUtil;
import com.card.learn.module.auth.model.vo.LoginUserInfoVO;
import com.card.learn.module.auth.model.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import com.card.learn.infrastructure.security.JwtAuthenticationFilter;
import com.card.learn.common.constant.UserStatus;

/**
 * 邮箱认证服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailAuthServiceImpl implements IEmailAuthService {

    private static final String EMAIL_VERIFY_PREFIX = "email:verify:";
    private static final String EMAIL_RESET_PREFIX = "email:reset:";
    private static final String EMAIL_ACTIVATE_PREFIX = "email:activate:";
    private static final String EMAIL_SEND_LAST_PREFIX = "email:send:last:";
    private static final String EMAIL_SEND_COUNT_PREFIX = "email:send:count:";
    private static final String EMAIL_FAIL_PREFIX = "email:fail:";
    private static final String USER_DELETED_PREFIX = "user:deleted:";
    private static final int EMAIL_CODE_MAX_FAIL = 5;
    private static final long EMAIL_FAIL_TTL_MINUTES = 10;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ISysUserService userService;

    private final IEmailService emailService;

    private final ISysConfigService configService;

    private final RedisTemplate<String, Object> redisTemplate;

    private final PasswordEncoder passwordEncoder;

    private final JwtUtil jwtUtil;

    @Value("${email.verify-code-ttl:300}")
    private int verifyCodeTtl;

    @Value("${email.activate-code-ttl:86400}")
    private int activateCodeTtl;

    @Value("${email.send-limit-per-day:10}")
    private int sendLimitPerDay;

    @Value("${email.send-interval-seconds:60}")
    private int sendIntervalSeconds;

    @Override
    public String sendEmailCode(String email, String type) {
        // 频率限制：60秒间隔
        String lastSendKey = EMAIL_SEND_LAST_PREFIX + email;
        if (Boolean.TRUE.equals(redisTemplate.hasKey(lastSendKey))) {
            throw new BusinessException(AppMessages.SEND_TOO_FREQUENT);
        }

        // 频率限制：每日上限
        String countKey = EMAIL_SEND_COUNT_PREFIX + email;
        Object countObj = redisTemplate.opsForValue().get(countKey);
        int count = countObj != null ? Integer.parseInt(countObj.toString()) : 0;
        if (count >= sendLimitPerDay) {
            throw new BusinessException(AppMessages.DAILY_SEND_LIMIT);
        }

        // 注册类型需检查邮箱未注册
        if (AppConstants.EMAIL_TYPE_REGISTER.equals(type) && userService.existsByEmail(email)) {
            throw new BusinessException(AppMessages.EMAIL_ALREADY_REGISTERED);
        }
        // 重置类型：邮箱未注册时静默返回，不暴露用户是否存在
        if (AppConstants.EMAIL_TYPE_RESET.equals(type) && !userService.existsByEmail(email)) {
            return UUID.randomUUID().toString();
        }

        // 生成验证码
        String code = generateVerifyCode();
        String codeKey = UUID.randomUUID().toString();

        // 存储验证码到Redis
        String redisKey;
        if (AppConstants.EMAIL_TYPE_REGISTER.equals(type)) {
            redisKey = EMAIL_VERIFY_PREFIX + codeKey;
        } else {
            redisKey = EMAIL_RESET_PREFIX + codeKey;
        }
        redisTemplate.opsForValue().set(redisKey, email + ":" + code, verifyCodeTtl, TimeUnit.SECONDS);

        // 更新频率限制
        redisTemplate.opsForValue().set(lastSendKey, "1", sendIntervalSeconds, TimeUnit.SECONDS);
        redisTemplate.opsForValue().set(countKey, String.valueOf(count + 1), 24, TimeUnit.HOURS);

        // 发送邮件
        if (AppConstants.EMAIL_TYPE_REGISTER.equals(type)) {
            emailService.sendVerifyCode(email, code);
        } else {
            emailService.sendResetCode(email, code);
        }

        return codeKey;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Object register(EmailRegisterDTO dto) {
        // 验证密码格式
        if (!isValidPassword(dto.getPassword())) {
            throw new BusinessException(AppMessages.PASSWORD_FORMAT_INVALID);
        }

        // 检查邮箱未注册（活跃用户）
        if (userService.existsByEmail(dto.getEmail())) {
            throw new BusinessException(AppMessages.EMAIL_ALREADY_REGISTERED);
        }

        // 验证验证码
        String redisKey = EMAIL_VERIFY_PREFIX + dto.getCodeKey();
        String cached = (String) redisTemplate.opsForValue().get(redisKey);
        if (cached == null) {
            throw new BusinessException(AppMessages.CAPTCHA_EXPIRED);
        }
        String[] parts = cached.split(":");
        if (!parts[0].equals(dto.getEmail()) || !parts[1].equals(dto.getCode())) {
            recordCodeFailure(redisKey, dto.getCodeKey());
            throw new BusinessException(AppMessages.CAPTCHA_WRONG);
        }
        // 验证成功后删除验证码及失败计数
        redisTemplate.delete(redisKey);
        redisTemplate.delete(EMAIL_FAIL_PREFIX + dto.getCodeKey());

        // 读取配置：是否需要邮箱激活
        String activationRequired = configService.getConfigValue("email_activation_required");
        boolean needActivation = !"false".equals(activationRequired);

        // 检查是否存在已注销的同邮箱账号，若有则重新激活
        SysUser deletedUser = userService.getByEmailIncludeDeleted(dto.getEmail());
        SysUser user;
        if (deletedUser != null) {
            // 重新激活已注销账号：@TableLogic 下 updateById 会静默更新 0 行，
            // 必须走自定义 SQL 绕过逻辑删除条件才能真正恢复 del_flag='2' 的记录
            user = deletedUser;
            String encodedPassword = passwordEncoder.encode(dto.getPassword());
            String nickname = user.getUsername();
            String status = needActivation ? "1" : "0";
            boolean restored = userService.restoreDeletedUser(user.getUserId(), encodedPassword, nickname, status);
            if (!restored) {
                throw new BusinessException(AppMessages.SYSTEM_ERROR);
            }
            user.setPassword(encodedPassword);
            user.setNickname(nickname);
            user.setStatus(status);
            user.setDelFlag("0");
            // 清理注销标记，避免 JwtAuthenticationFilter 仍按已注销拒绝登录
            redisTemplate.delete(USER_DELETED_PREFIX + user.getUsername());
            log.info("重新激活已注销账号: userId={}, email={}", user.getUserId(), dto.getEmail());
        } else {
            // 生成用户名
            String username = generateUsername(dto.getEmail());

            // 创建新用户
            user = new SysUser();
            user.setUsername(username);
            user.setPassword(passwordEncoder.encode(dto.getPassword()));
            user.setNickname(username);
            user.setEmail(dto.getEmail());
            user.setStatus(needActivation ? "1" : "0"); // 需要激活=1，不需要=0
            user.setDelFlag("0");
            user.setSource(AppConstants.USER_SOURCE_EMAIL);
            userService.save(user);
        }

        if (needActivation) {
            // 生成激活码并发送激活邮件
            String activateCode = UUID.randomUUID().toString();
            String activateKey = UUID.randomUUID().toString();
            String activateRedisKey = EMAIL_ACTIVATE_PREFIX + activateKey;
            redisTemplate.opsForValue().set(activateRedisKey,
                    user.getUserId() + ":" + activateCode, activateCodeTtl, TimeUnit.SECONDS);

            String baseUrl = configService.getConfigValue("email_activate_url");
            if (baseUrl == null || baseUrl.isEmpty()) {
                baseUrl = "http://localhost:5173/auth/activate";
            }
            String activateUrl = baseUrl + "?code=" + activateCode + "&key=" + activateKey;
            emailService.sendActivateEmail(dto.getEmail(), user.getUsername(), activateUrl);

            log.info("用户注册成功（待激活）: username={}, email={}", user.getUsername(), dto.getEmail());
            return user.getUsername();
        } else {
            // 不需要激活，直接生成token返回
            String token = jwtUtil.generateToken(user.getUsername());

            LoginUserInfoVO userInfo = new LoginUserInfoVO();
            userInfo.setUserId(user.getUserId());
            userInfo.setUsername(user.getUsername());
            userInfo.setNickname(user.getNickname());
            userInfo.setEmail(user.getEmail());
            userInfo.setAvatar(user.getAvatar());
            userInfo.setRoles(new ArrayList<>());

            LoginVO loginVO = new LoginVO();
            loginVO.setToken(token);
            loginVO.setUser(userInfo);

            log.info("用户注册成功（已激活）: username={}, email={}", user.getUsername(), dto.getEmail());
            return loginVO;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginVO activate(String code, String key) {
        String redisKey = EMAIL_ACTIVATE_PREFIX + key;
        String cached = (String) redisTemplate.opsForValue().get(redisKey);
        if (cached == null) {
            throw new BusinessException(AppMessages.ACTIVATE_LINK_EXPIRED);
        }

        String[] parts = cached.split(":");
        Long userId = Long.parseLong(parts[0]);
        String storedCode = parts[1];

        if (!storedCode.equals(code)) {
            throw new BusinessException(AppMessages.ACTIVATE_LINK_INVALID);
        }

        SysUser user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(AppMessages.USER_NOT_FOUND);
        }
        if ("0".equals(user.getStatus())) {
            throw new BusinessException(AppMessages.ACCOUNT_ALREADY_ACTIVATED);
        }

        // 激活用户
        user.setStatus(UserStatus.ACTIVE.getCode());
        userService.updateById(user);

        // 删除激活码
        redisTemplate.delete(redisKey);

        // 生成token自动登录
        String token = jwtUtil.generateToken(user.getUsername());

        LoginUserInfoVO userInfo = new LoginUserInfoVO();
        userInfo.setUserId(user.getUserId());
        userInfo.setUsername(user.getUsername());
        userInfo.setNickname(user.getNickname());
        userInfo.setEmail(user.getEmail());
        userInfo.setAvatar(user.getAvatar());
        userInfo.setRoles(new ArrayList<>());

        LoginVO loginVO = new LoginVO();
        loginVO.setToken(token);
        loginVO.setUser(userInfo);

        log.info("用户激活成功: userId={}, username={}", userId, user.getUsername());
        return loginVO;
    }

    @Override
    public String sendResetCode(String email) {
        return sendEmailCode(email, AppConstants.EMAIL_TYPE_RESET);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(ResetPasswordDTO dto) {
        // 验证密码格式
        if (!isValidPassword(dto.getNewPassword())) {
            throw new BusinessException(AppMessages.PASSWORD_FORMAT_INVALID);
        }

        // 检查邮箱已注册（不暴露用户是否存在）
        SysUser user = userService.getByEmail(dto.getEmail());
        if (user == null) {
            throw new BusinessException(AppMessages.CAPTCHA_WRONG);
        }

        // 验证验证码
        String redisKey = EMAIL_RESET_PREFIX + dto.getCodeKey();
        String cached = (String) redisTemplate.opsForValue().get(redisKey);
        if (cached == null) {
            throw new BusinessException(AppMessages.CAPTCHA_EXPIRED);
        }
        String[] parts = cached.split(":");
        if (!parts[0].equals(dto.getEmail()) || !parts[1].equals(dto.getCode())) {
            recordCodeFailure(redisKey, dto.getCodeKey());
            throw new BusinessException(AppMessages.CAPTCHA_WRONG);
        }
        // 验证成功后删除验证码及失败计数
        redisTemplate.delete(redisKey);
        redisTemplate.delete(EMAIL_FAIL_PREFIX + dto.getCodeKey());

        // 更新密码
        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userService.updateById(user);
        // 改密后吊销该用户所有历史 token
        jwtUtil.invalidateUserTokens(user.getUsername());

        log.info("密码重置成功: email={}", dto.getEmail());
    }

    /**
     * 记录邮箱验证码校验失败次数，达到阈值后作废验证码
     */
    private void recordCodeFailure(String verifyRedisKey, String codeKey) {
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
     * 生成6位随机验证码（SecureRandom，防止被预测）
     */
    private String generateVerifyCode() {
        int code = 100000 + SECURE_RANDOM.nextInt(900000);
        return String.valueOf(code);
    }

    /**
     * 密码校验：6-20位，必须包含字母和数字
     */
    private boolean isValidPassword(String password) {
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
    private String generateUsername(String email) {
        String base = email.split("@")[0];
        // 保留字母和数字，移除特殊字符
        String cleaned = base.replaceAll("[^a-zA-Z0-9]", "");
        // 确保不以数字开头
        if (!cleaned.isEmpty() && Character.isDigit(cleaned.charAt(0))) {
            cleaned = "user" + cleaned;
        }
        // 如果清洗后为空，生成随机用户名
        if (cleaned.isEmpty()) {
            cleaned = "user" + System.currentTimeMillis() % 10000;
        }
        // 检查唯一性，冲突则追加数字
        return ensureUniqueUsername(cleaned);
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
