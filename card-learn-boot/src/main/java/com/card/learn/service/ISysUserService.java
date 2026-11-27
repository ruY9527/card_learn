package com.card.learn.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.dto.UserQueryDTO;
import com.card.learn.entity.SysUser;

import java.util.List;

/**
 * 后台用户Service
 */
public interface ISysUserService extends IService<SysUser> {

    /**
     * 根据用户名查询用户
     */
    SysUser getByUsername(String username);

    /**
     * 根据邮箱查询用户
     */
    SysUser getByEmail(String email);

    /**
     * 邮箱是否已存在
     */
    boolean existsByEmail(String email);

    /**
     * 用户名是否已存在
     */
    boolean existsByUsername(String username);

    /**
     * 分页查询用户
     */
    Page<SysUser> pageUsers(UserQueryDTO queryDTO);

    /**
     * 分配角色
     */
    void assignRoles(Long userId, List<Long> roleIds);

    /**
     * 重置密码
     */
    void resetPassword(Long userId, String password);

    /**
     * 验证密码
     */
    boolean checkPassword(Long userId, String rawPassword);

    /**
     * 根据邮箱查询用户（含已注销），用于重新注册时检测
     */
    SysUser getByEmailIncludeDeleted(String email);

    /**
     * 恢复已注销账号（绕过 @TableLogic），返回恢复是否成功
     */
    boolean restoreDeletedUser(Long userId, String password, String nickname, String status);

}