package com.card.learn.common.util;

import org.springframework.beans.BeanUtils;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 实体与 VO 之间的通用属性拷贝工具。
 *
 * 仅做同名字段浅拷贝，字段名与类型必须完全一致，以保证序列化后的 JSON 契约不变。
 */
public final class BeanConvertUtil {

    private BeanConvertUtil() {
    }

    /**
     * 将源对象的同名属性拷贝到目标类型的新实例。
     *
     * @param source      源对象，为 null 时返回 null
     * @param targetClass 目标类型
     * @param <T>         目标类型泛型
     * @return 目标实例
     */
    public static <T> T convert(Object source, Class<T> targetClass) {
        if (source == null) {
            return null;
        }
        T target = newInstance(targetClass);
        BeanUtils.copyProperties(source, target);
        return target;
    }

    /**
     * 批量转换列表，保持顺序。
     *
     * @param source      源列表，为 null 或空时返回空列表
     * @param targetClass 目标类型
     * @param <T>         目标类型泛型
     * @return 目标列表
     */
    public static <T> List<T> convertList(List<?> source, Class<T> targetClass) {
        if (source == null || source.isEmpty()) {
            return new ArrayList<>();
        }
        List<T> result = new ArrayList<>(source.size());
        for (Object item : source) {
            result.add(convert(item, targetClass));
        }
        return result;
    }

    /**
     * 只读空列表，避免调用方拿到 null 后做额外判空。
     *
     * @param <T> 元素类型
     * @return 空列表
     */
    public static <T> List<T> emptyList() {
        return Collections.emptyList();
    }

    private static <T> T newInstance(Class<T> targetClass) {
        try {
            Constructor<T> constructor = targetClass.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("无法实例化目标类型: " + targetClass.getName(), e);
        }
    }
}
