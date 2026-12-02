package com.card.learn.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.module.system.model.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 后台用户Mapper
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    SysUser selectByUsername(@Param("username") String username);

    SysUser selectByEmail(@Param("email") String email);

    boolean existsByEmail(@Param("email") String email);

    boolean existsByUsername(@Param("username") String username);

    /**
     * 查询邮箱对应的用户（含已注销），用于重新注册时检测
     */
    SysUser selectByEmailIncludeDeleted(@Param("email") String email);

    Page<SysUser> selectPageByCondition(Page<SysUser> page, @Param("username") String username, @Param("status") String status);

    /**
     * 恢复已注销账号（绕过 @TableLogic 逻辑删除自动拼接）
     * 自定义 SQL 不会自动追加 del_flag='0' 条件，可物理更新 del_flag='2' 的记录
     */
    int restoreDeletedUser(@Param("userId") Long userId,
                           @Param("password") String password,
                           @Param("nickname") String nickname,
                           @Param("status") String status);

}