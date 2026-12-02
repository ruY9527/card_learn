package com.card.learn.module.auth.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 邮箱验证码Key VO
 */
@Data
public class EmailCodeKeyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 验证码Key，用于后续验证
     */
    private String codeKey;

    public EmailCodeKeyVO() {}

    public EmailCodeKeyVO(String codeKey) {
        this.codeKey = codeKey;
    }
}
