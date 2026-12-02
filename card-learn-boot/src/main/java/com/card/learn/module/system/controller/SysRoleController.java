package com.card.learn.module.system.controller;

import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.system.model.entity.SysRole;
import com.card.learn.module.system.service.ISysRoleService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.card.learn.module.system.model.vo.SysRoleVO;

/**
 * 角色管理控制器
 */
@RestController
@RequestMapping("/system/role")
@Api(tags = "角色管理")
@RequiredArgsConstructor
public class SysRoleController {

    private final ISysRoleService roleService;

    @GetMapping("/page")
    @ApiOperation("分页查询角色")
    public Result<Page<SysRoleVO>> page(
            @RequestParam(required = false) String roleName,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return Result.success(roleService.pageRoleVOs(roleName, pageNum, pageSize));
    }

    @GetMapping("/list")
    @ApiOperation("获取角色列表")
    public Result<List<SysRoleVO>> list() {
        return Result.success(roleService.listRoleVOs());
    }

    @GetMapping("/{id}")
    @ApiOperation("获取角色详情")
    public Result<SysRoleVO> getById(@PathVariable Long id) {
        return Result.success(roleService.getRoleVOById(id));
    }

    @PostMapping
    @ApiOperation("新增角色")
    public Result<Void> save(@RequestBody @Validated SysRole role) {
        roleService.save(role);
        return Result.success();
    }

    @PutMapping
    @ApiOperation("更新角色")
    public Result<Void> update(@RequestBody @Validated SysRole role) {
        roleService.updateById(role);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @ApiOperation("删除角色")
    public Result<Void> delete(@PathVariable Long id) {
        roleService.removeById(id);
        return Result.success();
    }

    @PutMapping("/assignMenus")
    @ApiOperation("分配菜单权限")
    public Result<Void> assignMenus(@RequestParam Long roleId, @RequestBody List<Long> menuIds) {
        roleService.assignMenus(roleId, menuIds);
        return Result.success();
    }

    @PutMapping("/changeStatus")
    @ApiOperation("修改角色状态")
    public Result<Void> changeStatus(@RequestParam Long roleId, @RequestParam String status) {
        SysRole role = roleService.getById(roleId);
        role.setStatus(status);
        roleService.updateById(role);
        return Result.success();
    }

}