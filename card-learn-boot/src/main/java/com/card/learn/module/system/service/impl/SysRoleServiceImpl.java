package com.card.learn.module.system.service.impl;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.system.model.entity.SysRoleMenu;
import com.card.learn.module.system.model.entity.SysRole;
import com.card.learn.module.system.model.entity.SysUserRole;
import com.card.learn.module.system.model.vo.SysRoleVO;
import com.card.learn.module.system.mapper.SysRoleMenuMapper;
import com.card.learn.module.system.mapper.SysRoleMapper;
import com.card.learn.module.system.mapper.SysUserRoleMapper;
import com.card.learn.module.system.service.ISysRoleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 角色Service实现
 */
@Service
@RequiredArgsConstructor
public class SysRoleServiceImpl extends ServiceImpl<SysRoleMapper, SysRole> implements ISysRoleService {

    private final SysRoleMenuMapper roleMenuMapper;

    private final SysUserRoleMapper userRoleMapper;

    private final SysRoleMapper roleMapper;

    @Override
    public Page<SysRole> pageRoles(String roleName, Integer pageNum, Integer pageSize) {
        Page<SysRole> page = new Page<>(pageNum, pageSize);
        return roleMapper.selectPageByCondition(page, roleName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignMenus(Long roleId, List<Long> menuIds) {
        // 先删除原有关联
        roleMenuMapper.deleteByRoleId(roleId);
        // 新增关联
        if (menuIds != null && !menuIds.isEmpty()) {
            for (Long menuId : menuIds) {
                SysRoleMenu roleMenu = new SysRoleMenu();
                roleMenu.setRoleId(roleId);
                roleMenu.setMenuId(menuId);
                roleMenuMapper.insert(roleMenu);
            }
        }
    }

    @Override
    public List<SysRole> selectRolesByUserId(Long userId) {
        List<SysUserRole> userRoles = userRoleMapper.selectByUserId(userId);
        if (userRoles.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> roleIds = userRoles.stream().map(SysUserRole::getRoleId).collect(Collectors.toList());
        return roleMapper.selectBatchIds(roleIds);
    }

    @Override
    public Page<SysRoleVO> pageRoleVOs(String roleName, Integer pageNum, Integer pageSize) {
        Page<SysRole> rolePage = pageRoles(roleName, pageNum, pageSize);
        Page<SysRoleVO> voPage = new Page<>(rolePage.getCurrent(), rolePage.getSize(), rolePage.getTotal());
        voPage.setRecords(BeanConvertUtil.convertList(rolePage.getRecords(), SysRoleVO.class));
        return voPage;
    }

    @Override
    public List<SysRoleVO> listRoleVOs() {
        return BeanConvertUtil.convertList(list(), SysRoleVO.class);
    }

    @Override
    public SysRoleVO getRoleVOById(Long roleId) {
        return BeanConvertUtil.convert(getById(roleId), SysRoleVO.class);
    }

    @Override
    public List<SysRoleVO> listRoleVOsByUserId(Long userId) {
        return BeanConvertUtil.convertList(selectRolesByUserId(userId), SysRoleVO.class);
    }

}