package com.card.learn.module.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.card.learn.common.util.BeanConvertUtil;
import com.card.learn.module.system.model.entity.SysMenu;
import com.card.learn.module.system.model.vo.SysMenuVO;
import com.card.learn.module.system.mapper.SysMenuMapper;
import com.card.learn.module.system.service.ISysMenuService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 菜单Service实现
 */
@Service
public class SysMenuServiceImpl extends ServiceImpl<SysMenuMapper, SysMenu> implements ISysMenuService {

    @Override
    public List<SysMenu> selectMenusByUserId(Long userId) {
        return baseMapper.selectMenusByUserId(userId);
    }

    @Override
    public List<SysMenu> buildMenuTree(List<SysMenu> menus) {
        if (menus == null || menus.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, List<SysMenu>> menuMap = menus.stream()
                .collect(Collectors.groupingBy(SysMenu::getParentId));
        menus.forEach(menu -> menu.setChildren(menuMap.get(menu.getMenuId())));
        return menus.stream()
                .filter(menu -> menu.getParentId() == 0L)
                .collect(Collectors.toList());
    }

    @Override
    public List<Long> selectMenuIdsByRoleId(Long roleId) {
        return baseMapper.selectMenuIdsByRoleId(roleId);
    }

    @Override
    public List<SysMenuVO> listMenuVOs() {
        return BeanConvertUtil.convertList(list(), SysMenuVO.class);
    }

    @Override
    public List<SysMenuVO> listMenuTreeVOs() {
        return toVOList(buildMenuTree(list()));
    }

    @Override
    public List<SysMenuVO> listMenuVOsByUserId(Long userId) {
        return BeanConvertUtil.convertList(selectMenusByUserId(userId), SysMenuVO.class);
    }

    @Override
    public List<SysMenuVO> listMenuTreeVOsByUserId(Long userId) {
        return toVOList(buildMenuTree(selectMenusByUserId(userId)));
    }

    @Override
    public SysMenuVO getMenuVOById(Long menuId) {
        return BeanConvertUtil.convert(getById(menuId), SysMenuVO.class);
    }

    private List<SysMenuVO> toVOList(List<SysMenu> menus) {
        List<SysMenuVO> result = new ArrayList<>();
        if (menus == null || menus.isEmpty()) {
            return result;
        }
        for (SysMenu menu : menus) {
            SysMenuVO vo = BeanConvertUtil.convert(menu, SysMenuVO.class);
            if (vo == null) {
                continue;
            }
            // 叶子节点的 children 保持 null，与实体序列化结果完全一致
            if (menu.getChildren() == null || menu.getChildren().isEmpty()) {
                vo.setChildren(null);
            } else {
                vo.setChildren(toVOList(menu.getChildren()));
            }
            result.add(vo);
        }
        return result;
    }

}
