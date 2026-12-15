package com.card.learn.module.ai.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 内容摘要工具：用于卡片正反面内容变更检测（SHA-256 Hex）
 */
public final class ContentHashUtil {

    private ContentHashUtil() {
    }

    /**
     * 计算字符串的 SHA-256 十六进制摘要（小写）
     */
    public static String sha256(String text) {
        String source = text == null ? "" : text;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(source.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                String hex = Integer.toHexString(b & 0xFF);
                if (hex.length() == 1) {
                    builder.append('0');
                }
                builder.append(hex);
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * 计算卡片正反面内容摘要
     */
    public static String hashCard(String frontContent, String backContent) {
        String front = frontContent == null ? "" : frontContent;
        String back = backContent == null ? "" : backContent;
        return sha256(front + "\n" + back);
    }
}
