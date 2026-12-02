package com.card.learn.module.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.system.model.entity.SysRole;
import com.card.learn.module.system.model.vo.SysRoleVO;

import java.util.List;

/**
 * 角色Service
 */
public interface ISysRoleService extends IService<SysRole> {

    /**
     * 分页查询角色
     */
    Page<SysRole> pageRoles(String roleName, Integer pageNum, Integer pageSize);

    /**
     * 分配菜单权限
     */
    void assignMenus(Long roleId, List<Long> menuIds);

    /**
     * 根据用户ID查询角色列表
     */
    List<SysRole> selectRolesByUserId(Long userId);

    /**
     * 分页查询角色VO（对外返回用，避免直接暴露实体）
     */
    Page<SysRoleVO> pageRoleVOs(String roleName, Integer pageNum, Integer pageSize);

    /**
     * 查询全部角色VO（对外返回用，避免直接暴露实体）
     */
    List<SysRoleVO> listRoleVOs();

    /**
     * 根据主键查询角色VO（对外返回用，避免直接暴露实体）
     */
    SysRoleVO getRoleVOById(Long roleId);

    /**
     * 根据用户ID查询角色VO列表（对外返回用，避免直接暴露实体）
     */
    List<SysRoleVO> listRoleVOsByUserId(Long userId);

}