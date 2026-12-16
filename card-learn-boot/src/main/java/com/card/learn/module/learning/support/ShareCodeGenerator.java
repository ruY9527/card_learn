package com.card.learn.module.learning.support;

import java.security.SecureRandom;

/**
 * 卡组分享码生成器（8 位大写字母+数字，去除易混淆字符）。
 */
public final class ShareCodeGenerator {

    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private static final SecureRandom RANDOM = new SecureRandom();

    private ShareCodeGenerator() {}

    /** 生成 8 位分享码 */
    public static String generate() {
        StringBuilder builder = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            builder.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        }
        return builder.toString();
    }

    /** 校验分享码格式，避免脏值打到数据库 */
    public static boolean isValid(String code) {
        if (code == null || code.length() != 8) {
            return false;
        }
        for (int i = 0; i < code.length(); i++) {
            if (new String(ALPHABET).indexOf(code.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }
}
