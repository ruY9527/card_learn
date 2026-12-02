package com.card.learn.module.auth.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.auth.model.dto.LoginDTO;
import com.card.learn.module.auth.service.AuthService;
import com.card.learn.module.auth.model.vo.LoginVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序认证控制器
 */
@RestController
@RequestMapping("/miniprogram")
@Api(tags = "小程序公开接口")
@RequiredArgsConstructor
public class MiniAuthController {

    private final AuthService authService;

    /**
     * 小程序用户登录
     */
    @PostMapping("/login")
    @ApiOperation("小程序用户登录")
    public Result<LoginVO> login(@RequestBody @Validated LoginDTO params) {
        return Result.success(authService.miniLogin(params));
    }
}
