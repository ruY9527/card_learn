package com.card.learn.module.learning.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.io.Serializable;

/**
 * 卡组新增/编辑请求
 */
@Data
public class UserDeckDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deckId;

    @NotBlank(message = "卡组名称不能为空")
    private String deckName;

    private String description;

    private String coverTheme = "indigo";

    /** 0私密 1公开 */
    private Integer isPublic = 0;
}
