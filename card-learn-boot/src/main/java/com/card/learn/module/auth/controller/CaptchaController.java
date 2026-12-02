package com.card.learn.module.auth.controller;

import com.card.learn.common.model.Result;
import com.card.learn.module.auth.service.CaptchaService;
import com.card.learn.module.auth.model.vo.CaptchaVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 验证码控制器
 */
@RestController
@RequestMapping("/captcha")
@Api(tags = "验证码管理")
@RequiredArgsConstructor
public class CaptchaController {

    private final CaptchaService captchaService;

    /**
     * 生成验证码
     */
    @GetMapping("/generate")
    @ApiOperation("生成验证码")
    public Result<CaptchaVO> generate() {
        return Result.success(captchaService.generate());
    }

}
