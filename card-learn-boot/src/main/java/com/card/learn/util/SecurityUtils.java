package com.card.learn.util;

import com.card.learn.entity.SysUser;
import com.card.learn.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 从 SecurityContext 安全获取当前登录用户。
 * Token 仅含 username，principal 保持 String，避免破坏既有控制器强转契约。
 */
@Component
public class SecurityUtils {

    private static final String ANONYMOUS = "anonymousUser";

    @Autowired
    private ISysUserService userService;

    /** 当前登录用户名，未登录返回 null */
    public String getCurrentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (!(principal instanceof String) || ANONYMOUS.equals(principal)) {
            return null;
        }
        return (String) principal;
    }

    /** 当前登录用户 ID，未登录或用户不存在返回 null */
    public Long getCurrentUserId() {
        String username = getCurrentUsername();
        if (username == null) {
            return null;
        }
        SysUser user = userService.getByUsername(username);
        return user == null ? null : user.getUserId();
    }
}
