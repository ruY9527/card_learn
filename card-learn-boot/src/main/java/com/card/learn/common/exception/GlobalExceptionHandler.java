package com.card.learn.common.exception;

import com.card.learn.common.constant.AppMessages;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.common.model.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 全局异常处理
 * 运行时异常不再直接向前端暴露原始 getMessage()：仅放行 AppMessages 中定义的用户可见常量，
 * 其余一律返回统一系统错误文案，避免泄露内部堆栈/SQL/路径等信息。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** AppMessages 中 public static String 常量的值集合（用户可见文案白名单） */
    private static final Set<String> USER_FACING_MESSAGES = loadUserFacingMessages();

    /**
     * 参数校验异常（@Valid @RequestBody）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        log.warn("参数校验失败: {}", message);
        return Result.error(HttpStatus.BAD_REQUEST.value(), message);
    }

    /**
     * 参数绑定异常（表单/查询参数）
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBind(BindException e) {
        String message = e.getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));
        log.warn("参数绑定失败: {}", message);
        return Result.error(HttpStatus.BAD_REQUEST.value(), message);
    }

    /**
     * 缺少请求参数
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e) {
        log.warn("缺少请求参数: {}", e.getParameterName());
        return Result.error(HttpStatus.BAD_REQUEST.value(), "缺少参数: " + e.getParameterName());
    }

    /**
     * 参数类型不匹配
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("参数类型不匹配: {}", e.getName());
        return Result.error(HttpStatus.BAD_REQUEST.value(), "参数类型错误: " + e.getName());
    }

    /**
     * 请求方法不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        log.warn("不支持的请求方法: {}", e.getMethod());
        return Result.error(HttpStatus.METHOD_NOT_ALLOWED.value(), "不支持的请求方法: " + e.getMethod());
    }

    /**
     * 404
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public Result<Void> handleNotFound(NoHandlerFoundException e) {
        log.warn("接口不存在: {} {}", e.getHttpMethod(), e.getRequestURL());
        return Result.error(HttpStatus.NOT_FOUND.value(), "接口不存在");
    }

    /**
     * 业务异常（可预期的业务错误，返回具体消息给客户端）
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 运行时异常（兼容旧代码中直接抛出的RuntimeException）
     */
    @ExceptionHandler(RuntimeException.class)
    public Result<Void> handleRuntimeException(RuntimeException e) {
        log.error("运行时异常:", e);
        String message = e.getMessage();
        if (message != null && USER_FACING_MESSAGES.contains(message)) {
            return Result.error(message);
        }
        return Result.error(AppMessages.SYSTEM_ERROR);
    }

    /**
     * 兜底异常（不泄露内部信息）
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常:", e);
        return Result.error(AppMessages.SYSTEM_ERROR);
    }

    /**
     * 反射扫描 AppMessages 的用户可见常量
     */
    private static Set<String> loadUserFacingMessages() {
        Set<String> messages = new HashSet<>();
        try {
            for (Field field : AppMessages.class.getDeclaredFields()) {
                if (Modifier.isPublic(field.getModifiers())
                        && Modifier.isStatic(field.getModifiers())
                        && field.getType() == String.class) {
                    Object value = field.get(null);
                    if (value instanceof String && !((String) value).isEmpty()) {
                        messages.add((String) value);
                    }
                }
            }
        } catch (IllegalAccessException e) {
            log.warn("加载用户可见异常文案白名单失败", e);
        }
        return messages;
    }

}
