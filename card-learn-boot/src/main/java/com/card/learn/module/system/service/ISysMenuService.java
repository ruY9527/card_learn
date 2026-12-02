package com.card.learn.module.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.card.learn.module.system.model.entity.SysMenu;
import com.card.learn.module.system.model.vo.SysMenuVO;

import java.util.List;

/**
 * 菜单Service
 */
public interface ISysMenuService extends IService<SysMenu> {

    /**
     * 根据用户ID查询菜单权限列表
     */
    List<SysMenu> selectMenusByUserId(Long userId);

    /**
     * 构建菜单树形结构
     */
    List<SysMenu> buildMenuTree(List<SysMenu> menus);

    /**
     * 根据角色ID查询菜单ID列表
     */
    List<Long> selectMenuIdsByRoleId(Long roleId);

    /**
     * 查询全部菜单VO列表（对外返回用，避免直接暴露实体）
     */
    List<SysMenuVO> listMenuVOs();

    /**
     * 查询全部菜单树VO（对外返回用，避免直接暴露实体）
     */
    List<SysMenuVO> listMenuTreeVOs();

    /**
     * 根据用户ID查询菜单VO列表（对外返回用，避免直接暴露实体）
     */
    List<SysMenuVO> listMenuVOsByUserId(Long userId);

    /**
     * 根据用户ID查询菜单树VO（对外返回用，避免直接暴露实体）
     */
    List<SysMenuVO> listMenuTreeVOsByUserId(Long userId);

    /**
     * 根据主键查询菜单VO（对外返回用，避免直接暴露实体）
     */
    SysMenuVO getMenuVOById(Long menuId);

}
