package com.card.learn.module.auth.service.impl;

import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.constant.UserStatus;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.mail.IEmailService;
import com.card.learn.infrastructure.security.JwtUtil;
import com.card.learn.module.auth.model.dto.EmailRegisterDTO;
import com.card.learn.module.auth.model.dto.ResetPasswordDTO;
import com.card.learn.module.auth.model.vo.LoginVO;
import com.card.learn.module.auth.service.IEmailAuthService;
import com.card.learn.module.auth.support.EmailAuthCodeSupport;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysConfigService;
import com.card.learn.module.system.service.ISysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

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
    private static final String USER_DELETED_PREFIX = "user:deleted:";

    private final ISysUserService userService;
    private final IEmailService emailService;
    private final ISysConfigService configService;
    private final RedisTemplate<String, Object> redisTemplate;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final EmailAuthCodeSupport codeSupport;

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
        String lastSendKey = EMAIL_SEND_LAST_PREFIX + email;
        if (Boolean.TRUE.equals(redisTemplate.hasKey(lastSendKey))) {
            throw new BusinessException(AppMessages.SEND_TOO_FREQUENT);
        }

        String countKey = EMAIL_SEND_COUNT_PREFIX + email;
        Object countObj = redisTemplate.opsForValue().get(countKey);
        int count = countObj != null ? Integer.parseInt(countObj.toString()) : 0;
        if (count >= sendLimitPerDay) {
            throw new BusinessException(AppMessages.DAILY_SEND_LIMIT);
        }

        if (AppConstants.EMAIL_TYPE_REGISTER.equals(type) && userService.existsByEmail(email)) {
            throw new BusinessException(AppMessages.EMAIL_ALREADY_REGISTERED);
        }
        // 重置类型：邮箱未注册时静默返回，不暴露用户是否存在
        if (AppConstants.EMAIL_TYPE_RESET.equals(type) && !userService.existsByEmail(email)) {
            return UUID.randomUUID().toString();
        }

        String code = codeSupport.generateVerifyCode();
        String codeKey = UUID.randomUUID().toString();
        String redisKey = AppConstants.EMAIL_TYPE_REGISTER.equals(type)
                ? EMAIL_VERIFY_PREFIX + codeKey
                : EMAIL_RESET_PREFIX + codeKey;
        redisTemplate.opsForValue().set(redisKey, email + ":" + code, verifyCodeTtl, TimeUnit.SECONDS);
        redisTemplate.opsForValue().set(lastSendKey, "1", sendIntervalSeconds, TimeUnit.SECONDS);
        redisTemplate.opsForValue().set(countKey, String.valueOf(count + 1), 24, TimeUnit.HOURS);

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
        if (!codeSupport.isValidPassword(dto.getPassword())) {
            throw new BusinessException(AppMessages.PASSWORD_FORMAT_INVALID);
        }
        if (userService.existsByEmail(dto.getEmail())) {
            throw new BusinessException(AppMessages.EMAIL_ALREADY_REGISTERED);
        }
        codeSupport.verifyAndConsumeCode(EMAIL_VERIFY_PREFIX + dto.getCodeKey(),
                dto.getCodeKey(), dto.getEmail(), dto.getCode());

        String activationRequired = configService.getConfigValue("email_activation_required");
        boolean needActivation = !"false".equals(activationRequired);
        SysUser user = createOrRestoreUser(dto, needActivation);

        if (needActivation) {
            String activateCode = UUID.randomUUID().toString();
            String activateKey = UUID.randomUUID().toString();
            redisTemplate.opsForValue().set(EMAIL_ACTIVATE_PREFIX + activateKey,
                    user.getUserId() + ":" + activateCode, activateCodeTtl, TimeUnit.SECONDS);

            String baseUrl = configService.getConfigValue("email_activate_url");
            if (baseUrl == null || baseUrl.isEmpty()) {
                baseUrl = "http://localhost:5173/auth/activate";
            }
            emailService.sendActivateEmail(dto.getEmail(), user.getUsername(),
                    baseUrl + "?code=" + activateCode + "&key=" + activateKey);
            log.info("用户注册成功（待激活）: username={}, email={}", user.getUsername(), dto.getEmail());
            return user.getUsername();
        }

        LoginVO loginVO = codeSupport.buildLoginVO(user);
        log.info("用户注册成功（已激活）: username={}, email={}", user.getUsername(), dto.getEmail());
        return loginVO;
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
        if (!parts[1].equals(code)) {
            throw new BusinessException(AppMessages.ACTIVATE_LINK_INVALID);
        }
        SysUser user = userService.getById(userId);
        if (user == null) {
            throw new BusinessException(AppMessages.USER_NOT_FOUND);
        }
        if ("0".equals(user.getStatus())) {
            throw new BusinessException(AppMessages.ACCOUNT_ALREADY_ACTIVATED);
        }
        user.setStatus(UserStatus.ACTIVE.getCode());
        userService.updateById(user);
        redisTemplate.delete(redisKey);

        LoginVO loginVO = codeSupport.buildLoginVO(user);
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
        if (!codeSupport.isValidPassword(dto.getNewPassword())) {
            throw new BusinessException(AppMessages.PASSWORD_FORMAT_INVALID);
        }
        SysUser user = userService.getByEmail(dto.getEmail());
        if (user == null) {
            throw new BusinessException(AppMessages.CAPTCHA_WRONG);
        }
        codeSupport.verifyAndConsumeCode(EMAIL_RESET_PREFIX + dto.getCodeKey(),
                dto.getCodeKey(), dto.getEmail(), dto.getCode());

        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userService.updateById(user);
        // 改密后吊销该用户所有历史 token
        jwtUtil.invalidateUserTokens(user.getUsername());
        log.info("密码重置成功: email={}", dto.getEmail());
    }

    private SysUser createOrRestoreUser(EmailRegisterDTO dto, boolean needActivation) {
        SysUser deletedUser = userService.getByEmailIncludeDeleted(dto.getEmail());
        String status = needActivation ? "1" : "0";
        if (deletedUser != null) {
            // @TableLogic 下 updateById 会静默更新 0 行，必须走自定义 SQL 恢复 del_flag='2' 的记录
            String encodedPassword = passwordEncoder.encode(dto.getPassword());
            String nickname = deletedUser.getUsername();
            if (!userService.restoreDeletedUser(deletedUser.getUserId(), encodedPassword, nickname, status)) {
                throw new BusinessException(AppMessages.SYSTEM_ERROR);
            }
            deletedUser.setPassword(encodedPassword);
            deletedUser.setNickname(nickname);
            deletedUser.setStatus(status);
            deletedUser.setDelFlag("0");
            redisTemplate.delete(USER_DELETED_PREFIX + deletedUser.getUsername());
            log.info("重新激活已注销账号: userId={}, email={}", deletedUser.getUserId(), dto.getEmail());
            return deletedUser;
        }
        String username = codeSupport.generateUsername(dto.getEmail());
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(username);
        user.setEmail(dto.getEmail());
        user.setStatus(status);
        user.setDelFlag("0");
        user.setSource(AppConstants.USER_SOURCE_EMAIL);
        userService.save(user);
        return user;
    }
}
