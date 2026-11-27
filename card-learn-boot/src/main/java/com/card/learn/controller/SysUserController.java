package com.card.learn.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.card.learn.common.AppConstants;
import com.card.learn.common.AppMessages;
import com.card.learn.common.Result;
import com.card.learn.dto.UserQueryDTO;
import com.card.learn.entity.SysUser;
import com.card.learn.entity.SysRole;
import com.card.learn.service.ISysUserService;
import com.card.learn.service.ISysRoleService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.card.learn.vo.UserDetailVO;
import com.card.learn.vo.UserVO;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户管理控制器
 */
@RestController
@RequestMapping("/system/user")
@Api(tags = "用户管理")
public class SysUserController {

    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysRoleService roleService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @GetMapping("/page")
    @ApiOperation("分页查询用户")
    public Result<Page<UserVO>> page(UserQueryDTO queryDTO) {
        Page<SysUser> userPage = userService.pageUsers(queryDTO);
        Page<UserVO> voPage = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
        voPage.setRecords(userPage.getRecords().stream().map(this::toUserVO).collect(Collectors.toList()));
        return Result.success(voPage);
    }

    @GetMapping("/list")
    @ApiOperation("获取全部用户列表")
    public Result<List<UserVO>> list() {
        return Result.success(userService.list().stream().map(this::toUserVO).collect(Collectors.toList()));
    }

    @GetMapping("/detail/{id}")
    @ApiOperation("获取用户详情")
    public Result<UserDetailVO> getById(@PathVariable Long id) {
        SysUser user = userService.getById(id);
        List<SysRole> roles = roleService.selectRolesByUserId(id);
        UserDetailVO detail = new UserDetailVO();
        detail.setUser(toUserVO(user));
        detail.setRoles(roles);
        return Result.success(detail);
    }

    @PostMapping
    @ApiOperation("新增用户")
    public Result<Void> save(@RequestBody @Validated SysUser user) {
        // 检查用户名是否存在
        if (userService.getByUsername(user.getUsername()) != null) {
            return Result.error(AppMessages.USERNAME_ALREADY_EXISTS);
        }
        // 对密码进行BCrypt加密
        if (user.getPassword() == null || user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode("123456")); // 默认密码
        } else {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        }
        // 默认状态为正常
        if (user.getStatus() == null || user.getStatus().isEmpty()) {
            user.setStatus("0");
        }
        // 默认来源为管理员添加
        if (user.getSource() == null || user.getSource().isEmpty()) {
            user.setSource(AppConstants.USER_SOURCE_ADMIN);
        }
        userService.save(user);
        return Result.success();
    }

    @PutMapping
    @ApiOperation("更新用户")
    public Result<Void> update(@RequestBody @Validated SysUser user) {
        // 如果传递了密码，需要进行加密处理
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        } else {
            // 密码为空时不更新密码字段，保留原密码
            SysUser existingUser = user.getUserId() != null ? userService.getById(user.getUserId()) : null;
            if (existingUser != null) {
                user.setPassword(existingUser.getPassword());
            } else {
                user.setPassword(null);
            }
        }
        userService.updateById(user);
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
        SysUser user = userService.getById(userId);
        if (user == null) {
            return Result.error(AppMessages.USER_NOT_FOUND);
        }
        user.setStatus(status);
        userService.updateById(user);
        return Result.success();
    }

    private UserVO toUserVO(SysUser user) {
        if (user == null) {
            return null;
        }
        UserVO vo = new UserVO();
        vo.setUserId(user.getUserId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setAvatar(user.getAvatar());
        vo.setStatus(user.getStatus());
        vo.setSource(user.getSource());
        vo.setCreateBy(user.getCreateBy());
        vo.setCreateTime(user.getCreateTime());
        vo.setUpdateBy(user.getUpdateBy());
        vo.setUpdateTime(user.getUpdateTime());
        return vo;
    }

}