package com.card.learn.infrastructure.web;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * 高成本接口统一频控切面（v3.1）
 * <p>在 Controller 执行前按请求 URI 匹配保护路径，仅对登录用户按分钟限流；Redis 异常自动放行。</p>
 */
@Aspect
@Component
@RequiredArgsConstructor
public class RateLimitAspect {

    private final RateLimitSupport rateLimitSupport;
    private final SecurityUtils securityUtils;

    @Pointcut("execution(* com.card.learn..controller..*.*(..))")
    public void controllerPointcut() {
    }

    @Before("controllerPointcut()")
    public void enforceRateLimit() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return;
        }
        HttpServletRequest request = attributes.getRequest();
        String scene = rateLimitSupport.matchScene(request.getRequestURI());
        if (scene == null) {
            return;
        }
        Long userId = securityUtils.getCurrentUserId();
        if (!rateLimitSupport.tryAcquire(scene, userId)) {
            throw new BusinessException("操作过于频繁，请稍后再试");
        }
    }
}
