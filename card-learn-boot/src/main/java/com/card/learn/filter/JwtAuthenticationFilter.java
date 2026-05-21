package com.card.learn.filter;

import com.card.learn.entity.SysUser;
import com.card.learn.mapper.SysUserMapper;
import com.card.learn.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/**
 * JWT认证过滤器
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String USER_DELETED_PREFIX = "user:deleted:";

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        // 从请求头获取token
        String token = getTokenFromRequest(request);

        if (StringUtils.hasText(token) && jwtUtil.validateToken(token)) {
            // 从token中获取用户名
            String username = jwtUtil.getUsernameFromToken(token);

            // 检查用户是否已被注销（Redis缓存，避免每次查库）
            String cacheKey = USER_DELETED_PREFIX + username;
            Boolean isDeleted = redisTemplate.hasKey(cacheKey);
            if (Boolean.TRUE.equals(isDeleted)) {
                // 用户已注销，不设置认证
                filterChain.doFilter(request, response);
                return;
            }

            // 首次检查或缓存过期：查询数据库确认用户存在且未被删除
            SysUser user = userMapper.selectByUsername(username);
            if (user == null) {
                // 用户不存在或已被删除，写入缓存标记
                redisTemplate.opsForValue().set(cacheKey, "1", 5, TimeUnit.MINUTES);
                filterChain.doFilter(request, response);
                return;
            }

            // 创建认证对象
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    username, null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER"))
            );

            // 设置到SecurityContext
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }

    /**
     * 从请求头获取token
     */
    private String getTokenFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }

}