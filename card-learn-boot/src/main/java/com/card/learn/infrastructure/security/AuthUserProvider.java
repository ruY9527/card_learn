package com.card.learn.infrastructure.security;

import java.util.List;

/**
 * 认证用户信息提供者（端口接口）。
 * infrastructure 层只依赖该抽象，具体实现由 system 模块提供，保证依赖方向不变。
 */
public interface AuthUserProvider {

    /**
     * 按登录名查询认证所需用户信息，不存在返回 null
     */
    AuthUserInfo findByUsername(String username);

    /**
     * 查询用户拥有的角色标识(roleKey)列表，无角色返回空列表
     */
    List<String> listRoleKeys(Long userId);

    /**
     * 按登录名查询用户ID，不存在返回 null
     */
    Long findUserIdByUsername(String username);
}
