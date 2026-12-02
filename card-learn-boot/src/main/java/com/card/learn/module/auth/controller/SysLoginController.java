package com.card.learn.module.auth.controller;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.model.Result;
import com.card.learn.module.auth.model.dto.DeleteAccountDTO;
import com.card.learn.module.auth.model.dto.EmailRegisterDTO;
import com.card.learn.module.auth.model.dto.LoginDTO;
import com.card.learn.module.auth.model.dto.ResetPasswordDTO;
import com.card.learn.module.auth.model.dto.SendEmailCodeDTO;
import com.card.learn.module.auth.model.dto.UpdateProfileDTO;
import com.card.learn.module.auth.service.AuthService;
import com.card.learn.module.auth.service.IEmailAuthService;
import com.card.learn.module.auth.model.vo.EmailCodeKeyVO;
import com.card.learn.module.auth.model.vo.LoginVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 登录控制器
 */
@RestController
@RequestMapping("/auth")
@Api(tags = "认证管理")
@RequiredArgsConstructor
public class SysLoginController {

    private final AuthService authService;
    private final IEmailAuthService emailAuthService;

    @PostMapping("/login")
    @ApiOperation("用户登录（支持用户名或邮箱）")
    public Result<LoginVO> login(@RequestBody LoginDTO loginDTO) {
        return Result.success(authService.login(loginDTO));
    }

    @PostMapping("/email-code/send")
    @ApiOperation("发送邮箱验证码")
    public Result<EmailCodeKeyVO> sendEmailCode(@Valid @RequestBody SendEmailCodeDTO dto) {
        String codeKey = emailAuthService.sendEmailCode(dto.getEmail(), dto.getType());
        return Result.success(AppMessages.CAPTCHA_SENT, new EmailCodeKeyVO(codeKey));
    }

    @PostMapping("/email/register")
    @ApiOperation("邮箱注册")
    public Result<?> emailRegister(@Valid @RequestBody EmailRegisterDTO dto) {
        Object result = emailAuthService.register(dto);
        if (result instanceof LoginVO) {
            return Result.success(AppMessages.REGISTER_SUCCESS, result);
        }
        return Result.success(AppMessages.REGISTER_SUCCESS_ACTIVATE, new EmailCodeKeyVO(result.toString()));
    }

    @GetMapping("/activate")
    @ApiOperation("激活账号")
    public Result<LoginVO> activate(@RequestParam String code, @RequestParam String key) {
        return Result.success(AppMessages.ACTIVATE_SUCCESS, emailAuthService.activate(code, key));
    }

    @PostMapping("/password/reset-code/send")
    @ApiOperation("发送重置密码验证码")
    public Result<EmailCodeKeyVO> sendResetCode(@Valid @RequestBody SendEmailCodeDTO dto) {
        String codeKey = emailAuthService.sendResetCode(dto.getEmail());
        return Result.success(AppMessages.CAPTCHA_SENT, new EmailCodeKeyVO(codeKey));
    }

    @PostMapping("/password/reset")
    @ApiOperation("重置密码")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordDTO dto) {
        emailAuthService.resetPassword(dto);
        return Result.success(AppMessages.PASSWORD_RESET_SUCCESS, null);
    }

    @PostMapping("/account/delete")
    @ApiOperation("注销账号")
    public Result<Void> deleteAccount(@Valid @RequestBody DeleteAccountDTO dto) {
        authService.deleteAccount(currentUsername(), dto);
        return Result.success(AppMessages.ACCOUNT_DELETE_SUCCESS, null);
    }

    @PutMapping("/profile")
    @ApiOperation("更新个人信息")
    public Result<Void> updateProfile(@RequestBody UpdateProfileDTO dto) {
        authService.updateProfile(currentUsername(), dto);
        return Result.success();
    }

    @PostMapping("/logout")
    @ApiOperation("用户登出")
    public Result<Void> logout(HttpServletRequest request) {
        authService.logout(request.getHeader("Authorization"));
        return Result.success();
    }

    /**
     * 获取当前登录用户名
     */
    private String currentUsername() {
        return (String) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
