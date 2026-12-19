package com.card.learn.common.util;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;

/**
 * 通用前置条件校验工具（消除各 ServiceImpl 重复的 requireUser / 参数校验样板）
 */
public final class Preconditions {

    private Preconditions() {
    }

    public static void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException(AppMessages.PLEASE_LOGIN_FIRST);
        }
    }

    public static <T> T requireNonNull(T value, String message) {
        if (value == null) {
            throw new BusinessException(message);
        }
        return value;
    }

    public static String requireNotBlank(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new BusinessException(message);
        }
        return value.trim();
    }
}
