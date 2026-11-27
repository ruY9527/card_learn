package com.card.learn.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.dto.UserQueryDTO;
import com.card.learn.entity.SysUser;
import com.card.learn.entity.SysUserRole;
import com.card.learn.mapper.SysUserMapper;
import com.card.learn.mapper.SysUserRoleMapper;
import com.card.learn.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 后台用户Service实现
 */
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements ISysUserService {

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private SysUserMapper userMapper;

    @Override
    public SysUser getByUsername(String username) {
        return userMapper.selectByUsername(username);
    }

    @Override
    public SysUser getByEmail(String email) {
        return userMapper.selectByEmail(email);
    }

    @Override
    public boolean existsByEmail(String email) {
        return userMapper.existsByEmail(email);
    }

    @Override
    public boolean existsByUsername(String username) {
        return userMapper.existsByUsername(username);
    }

    @Override
    public Page<SysUser> pageUsers(UserQueryDTO queryDTO) {
        Page<SysUser> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        return userMapper.selectPageByCondition(page, queryDTO.getUsername(), queryDTO.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long userId, List<Long> roleIds) {
        // 先删除原有关联
        userRoleMapper.deleteByUserId(userId);
        // 新增关联
        if (roleIds != null && !roleIds.isEmpty()) {
            for (Long roleId : roleIds) {
                SysUserRole userRole = new SysUserRole();
                userRole.setUserId(userId);
                userRole.setRoleId(roleId);
                userRoleMapper.insert(userRole);
            }
        }
    }

    @Override
    public void resetPassword(Long userId, String password) {
        SysUser user = getById(userId);
        if (user != null) {
            user.setPassword(passwordEncoder.encode(password));
            updateById(user);
        }
    }

    @Override
    public boolean checkPassword(Long userId, String rawPassword) {
        SysUser user = getById(userId);
        if (user != null && user.getPassword() != null) {
            return passwordEncoder.matches(rawPassword, user.getPassword());
        }
        return false;
    }

    @Override
    public SysUser getByEmailIncludeDeleted(String email) {
        return userMapper.selectByEmailIncludeDeleted(email);
    }

    @Override
    public boolean restoreDeletedUser(Long userId, String password, String nickname, String status) {
        return userMapper.restoreDeletedUser(userId, password, nickname, status) > 0;
    }

}