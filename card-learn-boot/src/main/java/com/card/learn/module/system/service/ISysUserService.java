package com.card.learn.module.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.system.model.dto.UserQueryDTO;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.model.vo.UserDetailVO;
import com.card.learn.module.system.model.vo.UserVO;

import java.util.List;

/**
 * 后台用户Service
 */
public interface ISysUserService extends IService<SysUser> {

    SysUser getByUsername(String username);

    SysUser getByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);

    Page<SysUser> pageUsers(UserQueryDTO queryDTO);

    void assignRoles(Long userId, List<Long> roleIds);

    void resetPassword(Long userId, String password);

    boolean checkPassword(Long userId, String rawPassword);

    SysUser getByEmailIncludeDeleted(String email);

    boolean restoreDeletedUser(Long userId, String password, String nickname, String status);

    // ==================== 管理端用户视图 ====================

    /**
     * 分页查询用户视图
     */
    Page<UserVO> pageUserVOs(UserQueryDTO queryDTO);

    /**
     * 查询全部用户视图
     */
    List<UserVO> listUserVOs();

    /**
     * 查询用户详情（含角色）
     */
    UserDetailVO getUserDetail(Long userId);

    /**
     * 新增用户（校验用户名唯一、密码加密、填充默认状态与来源）
     */
    void createUser(SysUser user);

    /**
     * 更新用户（密码为空时保留原密码）
     */
    void updateUser(SysUser user);

    /**
     * 修改用户状态
     */
    void changeStatus(Long userId, String status);
}
