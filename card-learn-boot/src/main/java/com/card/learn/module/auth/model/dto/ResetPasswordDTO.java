package com.card.learn.module.auth.model.dto;

import com.card.learn.common.constant.AppMessages;
import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/**
 * 重置密码请求DTO
 */
@Data
public class ResetPasswordDTO {

    @NotBlank(message = AppMessages.EMAIL_REQUIRED)
    @Email(message = "邮箱格式不正确")
    private String email;

    @NotBlank(message = "验证码不能为空")
    private String code;

    @NotBlank(message = "验证码key不能为空")
    private String codeKey;

    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 20, message = "密码长度需6-20位")
    private String newPassword;

}
