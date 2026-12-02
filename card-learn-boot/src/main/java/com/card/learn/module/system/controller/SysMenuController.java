package com.card.learn.module.system.controller;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.Result;
import com.card.learn.module.system.model.entity.SysMenu;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.model.vo.SysMenuVO;
import com.card.learn.module.system.service.ISysMenuService;
import com.card.learn.module.system.service.ISysUserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 菜单管理控制器
 */
@RestController
@RequestMapping("/system/menu")
@Api(tags = "菜单管理")
@RequiredArgsConstructor
public class SysMenuController {

    private final ISysMenuService menuService;

    private final ISysUserService userService;

    @GetMapping("/list")
    @ApiOperation("获取菜单列表")
    public Result<List<SysMenuVO>> list() {
        return Result.success(menuService.listMenuTreeVOs());
    }

    @GetMapping("/userMenus")
    @ApiOperation("获取指定用户菜单")
    public Result<List<SysMenuVO>> getUserMenus(@RequestParam Long userId) {
        return Result.success(menuService.listMenuTreeVOsByUserId(userId));
    }

    @GetMapping("/{id:\\d+}")
    @ApiOperation("获取菜单详情")
    public Result<SysMenuVO> getById(@PathVariable Long id) {
        return Result.success(menuService.getMenuVOById(id));
    }

    @GetMapping("/current")
    @ApiOperation("获取当前登录用户菜单")
    public Result<List<SysMenuVO>> getCurrentUserMenus() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        SysUser user = userService.getByUsername(username);
        if (user == null) {
            return Result.error(AppMessages.USER_NOT_FOUND);
        }
        return Result.success(menuService.listMenuTreeVOsByUserId(user.getUserId()));
    }

    @GetMapping("/roleMenus/{roleId}")
    @ApiOperation("获取角色的菜单ID列表")
    public Result<List<Long>> getRoleMenus(@PathVariable Long roleId) {
        return Result.success(menuService.selectMenuIdsByRoleId(roleId));
    }

    @PostMapping
    @ApiOperation("新增菜单")
    public Result<Void> save(@RequestBody @Validated SysMenu menu) {
        menuService.save(menu);
        return Result.success();
    }

    @PutMapping
    @ApiOperation("更新菜单")
    public Result<Void> update(@RequestBody @Validated SysMenu menu) {
        menuService.updateById(menu);
        return Result.success();
    }

    @DeleteMapping("/{id:\\d+}")
    @ApiOperation("删除菜单")
    public Result<Void> delete(@PathVariable Long id) {
        menuService.removeById(id);
        return Result.success();
    }

}
