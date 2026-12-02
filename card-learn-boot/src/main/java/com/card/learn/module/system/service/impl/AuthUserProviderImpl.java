package com.card.learn.module.system.service.impl;

import com.card.learn.infrastructure.security.AuthUserInfo;
import com.card.learn.infrastructure.security.AuthUserProvider;
import com.card.learn.module.system.mapper.SysUserMapper;
import com.card.learn.module.system.model.entity.SysRole;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 认证用户信息提供者实现。
 * 位于 system 模块，向上实现 infrastructure 层的端口接口，保持依赖方向为 module -> infrastructure。
 */
@Service
@RequiredArgsConstructor
public class AuthUserProviderImpl implements AuthUserProvider {

    private final SysUserMapper userMapper;

    private final ISysRoleService roleService;

    @Override
    public AuthUserInfo findByUsername(String username) {
        SysUser user = userMapper.selectByUsername(username);
        if (user == null) {
            return null;
        }
        return new AuthUserInfo(user.getUserId(), user.getUsername(), user.getStatus(), user.getDelFlag());
    }

    @Override
    public List<String> listRoleKeys(Long userId) {
        List<String> roleKeys = new ArrayList<>();
        List<SysRole> roles = roleService.selectRolesByUserId(userId);
        if (roles == null) {
            return roleKeys;
        }
        for (SysRole role : roles) {
            if (role.getRoleKey() != null) {
                roleKeys.add(role.getRoleKey());
            }
        }
        return roleKeys;
    }

    @Override
    public Long findUserIdByUsername(String username) {
        SysUser user = userMapper.selectByUsername(username);
        return user == null ? null : user.getUserId();
    }
}
