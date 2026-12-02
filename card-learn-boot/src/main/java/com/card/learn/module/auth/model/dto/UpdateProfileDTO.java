package com.card.learn.module.auth.model.dto;

import lombok.Data;

/**
 * 更新个人信息请求DTO
 */
@Data
public class UpdateProfileDTO {

    private String nickname;

    private String avatar;

}
