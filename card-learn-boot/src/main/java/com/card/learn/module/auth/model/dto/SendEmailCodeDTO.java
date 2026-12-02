package com.card.learn.module.auth.model.dto;

import com.card.learn.common.constant.AppMessages;
import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;

/**
 * 发送邮箱验证码请求DTO
 */
@Data
public class SendEmailCodeDTO {

    @NotBlank(message = AppMessages.EMAIL_REQUIRED)
    @Email(message = "邮箱格式不正确")
    private String email;

    /**
     * 验证码用途: register | reset（重置密码时可不传）
     */
    private String type;

}
