package com.card.learn.module.community.model.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 研友加油鼓励结果（v3.0）
 */
@Data
public class GroupCheerVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long groupId;

    private Long targetUserId;

    /** 本次是否计入有效加油（1 小时内同对同目标仅计 1 次） */
    private boolean counted;

    /** 该成员当前累计收到的加油次数 */
    private int cheerCount;

    private String message;
}
