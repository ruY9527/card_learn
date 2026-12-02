package com.card.learn.module.auth.service.impl;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.auth.model.dto.DeleteAccountDTO;
import com.card.learn.module.auth.model.dto.LoginDTO;
import com.card.learn.module.auth.model.dto.UpdateProfileDTO;
import com.card.learn.module.system.model.entity.SysMenu;
import com.card.learn.module.system.model.entity.SysRole;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.auth.service.AuthService;
import com.card.learn.module.auth.service.CaptchaService;
import com.card.learn.module.system.service.ISysMenuService;
import com.card.learn.module.system.service.ISysRoleService;
import com.card.learn.module.system.service.ISysUserService;
import com.card.learn.infrastructure.security.JwtUtil;
import com.card.learn.module.auth.model.vo.LoginUserInfoVO;
import com.card.learn.module.auth.model.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 统一认证服务实现
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String EMAIL_REGEX = "^[\\w.-]+@[\\w.-]+\\.\\w+$";

    private final CaptchaService captchaService;
    private final ISysUserService userService;
    private final ISysRoleService roleService;
    private final ISysMenuService menuService;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public LoginVO login(LoginDTO loginDTO) {
        captchaService.verify(loginDTO.getCaptchaKey(), loginDTO.getCaptcha());

        SysUser user = findUserByLoginId(loginDTO.getUsername(), loginDTO.getEmail());
        if (user == null) {
            throw new BusinessException(AppMessages.USER_NOT_FOUND);
        }
        if (!passwordEncoder.matches(loginDTO.getPassword(), user.getPassword())) {
            throw new BusinessException(AppMessages.PASSWORD_WRONG);
        }
        if ("1".equals(user.getStatus())) {
            throw new BusinessException(AppMessages.ACCOUNT_INACTIVE);
        }

        String token = jwtUtil.generateToken(user.getUsername());
        LoginVO loginVO = new LoginVO();
        loginVO.setToken(token);
        loginVO.setUser(buildFullUserInfo(user));
        return loginVO;
    }

    @Override
    public LoginVO miniLogin(LoginDTO loginDTO) {
        captchaService.verify(loginDTO.getCaptchaKey(), loginDTO.getCaptcha());

        if (loginDTO.getUsername() == null || loginDTO.getPassword() == null) {
            throw new BusinessException(AppMessages.USERNAME_PASSWORD_REQUIRED);
        }
        SysUser user = userService.getByUsername(loginDTO.getUsername());
        if (user == null) {
            throw new BusinessException(AppMessages.USER_NOT_FOUND);
        }
        if (!userService.checkPassword(user.getUserId(), loginDTO.getPassword())) {
            throw new BusinessException(AppMessages.PASSWORD_WRONG);
        }
        if ("1".equals(user.getStatus())) {
            throw new BusinessException(AppMessages.ACCOUNT_DISABLED);
        }

        String token = jwtUtil.generateToken(user.getUsername());
        LoginUserInfoVO userInfo = new LoginUserInfoVO();
        userInfo.setUserId(user.getUserId());
        userInfo.setNickname(user.getNickname() != null ? user.getNickname() : user.getUsername());
        userInfo.setAvatar(user.getAvatar());

        LoginVO loginVO = new LoginVO();
        loginVO.setToken(token);
        loginVO.setUser(userInfo);
        return loginVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAccount(String username, DeleteAccountDTO dto) {
        SysUser user = userService.getByUsername(username);
        if (user == null) {
            throw new BusinessException(AppMessages.USER_NOT_FOUND);
        }
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(AppMessages.PASSWORD_WRONG);
        }
        userService.removeById(user.getUserId());
        redisTemplate.opsForValue().set("user:deleted:" + username, "1", 5, TimeUnit.MINUTES);
        jwtUtil.invalidateUserTokens(username);
    }

    @Override
    public void updateProfile(String username, UpdateProfileDTO dto) {
        SysUser user = userService.getByUsername(username);
        if (user == null) {
            throw new BusinessException(AppMessages.USER_NOT_FOUND);
        }
        if (dto.getNickname() != null && !dto.getNickname().trim().isEmpty()) {
            user.setNickname(dto.getNickname().trim());
        }
        if (dto.getAvatar() != null) {
            user.setAvatar(dto.getAvatar());
        }
        userService.updateById(user);
    }

    @Override
    public void logout(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7);
            try {
                if (jwtUtil.validateToken(token)) {
                    jwtUtil.blacklistToken(token, jwtUtil.getJtiFromToken(token));
                }
            } catch (Exception ignored) {
                // token 无效时登出视为幂等成功
            }
        }
        SecurityContextHolder.clearContext();
    }

    private SysUser findUserByLoginId(String username, String email) {
        if (email != null && !email.isEmpty() && email.matches(EMAIL_REGEX)) {
            return userService.getByEmail(email);
        }
        if (username != null && !username.isEmpty()) {
            if (username.matches(EMAIL_REGEX)) {
                return userService.getByEmail(username);
            }
            return userService.getByUsername(username);
        }
        return null;
    }

    private LoginUserInfoVO buildFullUserInfo(SysUser user) {
        LoginUserInfoVO userInfo = new LoginUserInfoVO();
        userInfo.setUserId(user.getUserId());
        userInfo.setUsername(user.getUsername());
        userInfo.setNickname(user.getNickname());
        userInfo.setEmail(user.getEmail());
        userInfo.setAvatar(user.getAvatar());

        List<SysRole> roles = roleService.selectRolesByUserId(user.getUserId());
        if (roles != null && !roles.isEmpty()) {
            userInfo.setRoles(roles.stream().map(SysRole::getRoleKey).collect(Collectors.toList()));
        } else {
            userInfo.setRoles(new ArrayList<>());
        }

        List<SysMenu> menus = menuService.selectMenusByUserId(user.getUserId());
        userInfo.setMenus(menuService.buildMenuTree(menus));
        return userInfo;
    }
}
