package com.card.learn.infrastructure.security;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * JWT认证过滤器
 * - 校验 token 签名、黑名单(jti)、token version（改密/注销吊销）
 * - 校验用户状态（停用用户拒绝）
 * - 从数据库加载用户真实角色注入 GrantedAuthority
 * - principal 保持 String(username)，兼容既有控制器强转契约
 * 依赖倒置：用户与角色数据经 {@link AuthUserProvider} 端口获取，不直接依赖业务模块实体。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String USER_DELETED_PREFIX = "user:deleted:";

    private static final String USER_STATUS_DISABLED = "1";

    private static final String DEL_FLAG_DELETED = "2";

    private final JwtUtil jwtUtil;

    private final AuthUserProvider authUserProvider;

    private final RedisTemplate<String, Object> redisTemplate;

    public JwtAuthenticationFilter(JwtUtil jwtUtil,
                                   AuthUserProvider authUserProvider,
                                   RedisTemplate<String, Object> redisTemplate) {
        this.jwtUtil = jwtUtil;
        this.authUserProvider = authUserProvider;
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = getTokenFromRequest(request);

        if (StringUtils.hasText(token) && jwtUtil.validateToken(token)) {
            String username = jwtUtil.getUsernameFromToken(token);

            // 单 token 黑名单（登出）
            if (jwtUtil.isTokenBlacklisted(jwtUtil.getJtiFromToken(token))) {
                filterChain.doFilter(request, response);
                return;
            }

            // token 版本校验（改密/注销后批量吊销）
            if (jwtUtil.getTokenVersionFromToken(token) != jwtUtil.currentTokenVersion(username)) {
                filterChain.doFilter(request, response);
                return;
            }

            // 用户注销标记缓存
            String cacheKey = USER_DELETED_PREFIX + username;
            if (Boolean.TRUE.equals(redisTemplate.hasKey(cacheKey))) {
                filterChain.doFilter(request, response);
                return;
            }

            AuthUserInfo user = authUserProvider.findByUsername(username);
            if (user == null) {
                redisTemplate.opsForValue().set(cacheKey, "1", 5, TimeUnit.MINUTES);
                filterChain.doFilter(request, response);
                return;
            }

            // 停用/未激活用户拒绝认证
            if (USER_STATUS_DISABLED.equals(user.getStatus()) || DEL_FLAG_DELETED.equals(user.getDelFlag())) {
                filterChain.doFilter(request, response);
                return;
            }

            // 从数据库加载真实角色，前缀 ROLE_
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            List<String> roleKeys = authUserProvider.listRoleKeys(user.getUserId());
            if (roleKeys != null) {
                for (String roleKey : roleKeys) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + roleKey));
                }
            }
            if (authorities.isEmpty()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
            }

            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    username, null, Collections.unmodifiableList(authorities));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }

    private String getTokenFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
