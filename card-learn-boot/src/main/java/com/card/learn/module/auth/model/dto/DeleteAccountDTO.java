package com.card.learn.module.auth.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 用户注销账号请求DTO
 */
@Data
public class DeleteAccountDTO {

    @NotBlank(message = "密码不能为空")
    private String password;
}
