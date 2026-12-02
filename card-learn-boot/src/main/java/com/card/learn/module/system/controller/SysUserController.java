package com.card.learn.module.system.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.model.Result;
import com.card.learn.module.system.model.dto.UserQueryDTO;
import com.card.learn.module.system.model.entity.SysUser;
import com.card.learn.module.system.service.ISysUserService;
import com.card.learn.module.system.model.vo.UserDetailVO;
import com.card.learn.module.system.model.vo.UserVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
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
 * 用户管理控制器
 */
@RestController
@RequestMapping("/system/user")
@Api(tags = "用户管理")
@RequiredArgsConstructor
public class SysUserController {

    private final ISysUserService userService;

    @GetMapping("/page")
    @ApiOperation("分页查询用户")
    public Result<Page<UserVO>> page(UserQueryDTO queryDTO) {
        return Result.success(userService.pageUserVOs(queryDTO));
    }

    @GetMapping("/list")
    @ApiOperation("获取全部用户列表")
    public Result<List<UserVO>> list() {
        return Result.success(userService.listUserVOs());
    }

    @GetMapping("/detail/{id}")
    @ApiOperation("获取用户详情")
    public Result<UserDetailVO> getById(@PathVariable Long id) {
        return Result.success(userService.getUserDetail(id));
    }

    @PostMapping
    @ApiOperation("新增用户")
    public Result<Void> save(@RequestBody @Validated SysUser user) {
        userService.createUser(user);
        return Result.success();
    }

    @PutMapping
    @ApiOperation("更新用户")
    public Result<Void> update(@RequestBody @Validated SysUser user) {
        userService.updateUser(user);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @ApiOperation("删除用户")
    public Result<Void> delete(@PathVariable Long id) {
        userService.removeById(id);
        return Result.success();
    }

    @PutMapping("/resetPassword")
    @ApiOperation("重置密码")
    public Result<Void> resetPassword(@RequestParam Long userId, @RequestParam String password) {
        userService.resetPassword(userId, password);
        return Result.success();
    }

    @PutMapping("/assignRoles")
    @ApiOperation("分配角色")
    public Result<Void> assignRoles(@RequestParam Long userId, @RequestBody List<Long> roleIds) {
        userService.assignRoles(userId, roleIds);
        return Result.success();
    }

    @PutMapping("/changeStatus")
    @ApiOperation("修改用户状态")
    public Result<Void> changeStatus(@RequestParam Long userId, @RequestParam String status) {
        userService.changeStatus(userId, status);
        return Result.success();
    }
}
