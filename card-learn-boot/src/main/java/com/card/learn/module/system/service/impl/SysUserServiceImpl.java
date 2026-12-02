package com.card.learn.module.system.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.constant.AppConstants;
import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.system.model.dto.UserQueryDTO;
import com.card.learn.module.system.model.entity.SysRole;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.model.entity.SysUserRole;
import com.card.learn.module.system.mapper.SysUserMapper;
import com.card.learn.module.system.mapper.SysUserRoleMapper;
import com.card.learn.module.system.service.ISysRoleService;
import com.card.learn.module.system.service.ISysUserService;
import com.card.learn.module.system.model.vo.UserDetailVO;
import com.card.learn.module.system.model.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 后台用户Service实现
 */
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements ISysUserService {

    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final SysUserMapper userMapper;
    private final ISysRoleService roleService;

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

    // ==================== 管理端用户视图 ====================

    @Override
    public Page<UserVO> pageUserVOs(UserQueryDTO queryDTO) {
        Page<SysUser> userPage = pageUsers(queryDTO);
        Page<UserVO> voPage = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
        voPage.setRecords(userPage.getRecords().stream().map(this::toUserVO).collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public List<UserVO> listUserVOs() {
        return list().stream().map(this::toUserVO).collect(Collectors.toList());
    }

    @Override
    public UserDetailVO getUserDetail(Long userId) {
        SysUser user = getById(userId);
        List<SysRole> roles = roleService.selectRolesByUserId(userId);
        UserDetailVO detail = new UserDetailVO();
        detail.setUser(toUserVO(user));
        detail.setRoles(roles);
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createUser(SysUser user) {
        if (getByUsername(user.getUsername()) != null) {
            throw new BusinessException(AppMessages.USERNAME_ALREADY_EXISTS);
        }
        if (user.getPassword() == null || user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(AppConstants.DEFAULT_PASSWORD));
        } else {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        }
        if (user.getStatus() == null || user.getStatus().isEmpty()) {
            user.setStatus(AppConstants.USER_ACTIVE);
        }
        if (user.getSource() == null || user.getSource().isEmpty()) {
            user.setSource(AppConstants.USER_SOURCE_ADMIN);
        }
        save(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUser(SysUser user) {
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        } else {
            // 密码为空时不更新密码字段，保留原密码
            SysUser existingUser = user.getUserId() != null ? getById(user.getUserId()) : null;
            user.setPassword(existingUser != null ? existingUser.getPassword() : null);
        }
        updateById(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long userId, String status) {
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException(AppMessages.USER_NOT_FOUND);
        }
        user.setStatus(status);
        updateById(user);
    }

    private UserVO toUserVO(SysUser user) {
        if (user == null) {
            return null;
        }
        UserVO vo = new UserVO();
        vo.setUserId(user.getUserId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        vo.setSource(user.getSource());
        vo.setCreateBy(user.getCreateBy());
        vo.setCreateTime(user.getCreateTime());
        vo.setUpdateBy(user.getUpdateBy());
        vo.setUpdateTime(user.getUpdateTime());
        return vo;
    }
}
