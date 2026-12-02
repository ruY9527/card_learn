package com.card.learn.infrastructure.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 认证所需的用户最小视图。
 * 由 business 模块通过 {@link AuthUserProvider} 提供，避免 infrastructure 反向依赖业务模块实体。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthUserInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 登录名 */
    private String username;

    /** 账号状态(0正常 1停用) */
    private String status;

    /** 删除标志(0存在 2删除) */
    private String delFlag;
}
