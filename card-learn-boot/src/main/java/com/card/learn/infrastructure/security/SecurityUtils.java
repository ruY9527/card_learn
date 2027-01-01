package com.card.learn.infrastructure.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 从 SecurityContext 安全获取当前登录用户。
 * Token 仅含 username，principal 保持 String，避免破坏既有控制器强转契约。
 * 用户数据经 {@link AuthUserProvider} 端口获取，保持 infrastructure 不反向依赖业务模块。
 */
@Component
public class SecurityUtils {

    private static final String ANONYMOUS = "anonymousUser";

    private final AuthUserProvider authUserProvider;

    public SecurityUtils(AuthUserProvider authUserProvider) {
        this.authUserProvider = authUserProvider;
    }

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
        return authUserProvider.findUserIdByUsername(username);
    }

    /** 当前登录用户是否拥有任一指定权限标识（如 ROLE_admin / ROLE_system_admin） */
    public boolean hasAnyAuthority(String... authorities) {
        if (authorities == null || authorities.length == 0) {
            return false;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) {
            return false;
        }
        for (String required : authorities) {
            for (org.springframework.security.core.GrantedAuthority granted : auth.getAuthorities()) {
                if (required.equals(granted.getAuthority())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 当前登录用户是否为管理员 */
    public boolean isAdmin() {
        return hasAnyAuthority("ROLE_admin", "ROLE_system_admin");
    }

    /** 当前登录用户是否具备内容编辑权限 */
    public boolean isContentEditor() {
        return hasAnyAuthority("ROLE_admin", "ROLE_system_admin", "ROLE_content_editor");
    }

    /** 当前登录用户是否具备审核与社区治理权限 */
    public boolean isReviewer() {
        return hasAnyAuthority("ROLE_admin", "ROLE_system_admin", "ROLE_reviewer");
    }

    /** 当前登录用户是否具备数据分析只读权限 */
    public boolean isDataAnalyst() {
        return hasAnyAuthority("ROLE_admin", "ROLE_system_admin", "ROLE_data_analyst");
    }

    /** 当前登录用户是否为高级学习者（或管理员） */
    public boolean isPremiumLearner() {
        return hasAnyAuthority("ROLE_admin", "ROLE_system_admin", "ROLE_premium_learner");
    }
}
