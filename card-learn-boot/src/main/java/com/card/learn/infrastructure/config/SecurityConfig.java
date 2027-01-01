package com.card.learn.infrastructure.config;

import lombok.RequiredArgsConstructor;
import com.card.learn.infrastructure.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import com.card.learn.infrastructure.security.JwtAuthenticationEntryPoint;

/**
 * Spring Security配置
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.addAllowedOriginPattern("*");
        config.addAllowedHeader("*");
        config.addAllowedMethod("*");
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors().configurationSource(corsConfigurationSource())
            .and()
            .csrf().disable()
            .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            .and()
            .authorizeRequests()
            // v3.4 Obsidian 增量同步：登录用户可导出/预演，普通用户仅写自身待审草稿，
            // 仅管理员可直接更新主库（由 ObsidianSyncSupport 按 isAdmin() 判定）
            .antMatchers("/content/transfer/obsidian/export", "/content/transfer/obsidian/sync").authenticated()
            // 1) 系统与安全治理：仅超级管理员与系统管理员
            .antMatchers(
                "/system/**",
                "/ai/config",
                "/ai/config/**"
            ).hasAnyAuthority("ROLE_admin", "ROLE_system_admin")
            // 2) 数据统计与运维可观测（只读）：开放给数据分析师
            .antMatchers(HttpMethod.GET,
                "/dashboard/stats",
                "/dashboard/user-ranking",
                "/ai/usage/**",
                "/admin/ops/**",
                "/admin/learning/**",
                "/learning/admin/**"
            ).hasAnyAuthority("ROLE_admin", "ROLE_system_admin", "ROLE_data_analyst")
            // 3) 内容审核与社区治理：开放给审核员
            .antMatchers(
                "/card/audit/**",
                "/feedback/**",
                "/admin/comment/**",
                "/admin/plaza/**",
                "/admin/groups/**",
                "/admin/incentive/**"
            ).hasAnyAuthority("ROLE_admin", "ROLE_system_admin", "ROLE_reviewer")
            // 4) 内容生产与编排：开放给内容编辑员
            .antMatchers(
                "/card/batch",
                "/ai/convert/v2",
                "/ai/convert/url",
                "/content/pipeline/**",
                "/content/transfer/**",
                "/content/quality/**",
                "/content/question-bank/**",
                "/content/exam/**",
                "/content/graph/**"
            ).hasAnyAuthority("ROLE_admin", "ROLE_system_admin", "ROLE_content_editor")
            // 5) 其余后台管理接口兜底：强制管理员角色
            .antMatchers(
                "/admin/**",
                "/learning/admin/**",
                "/dashboard/stats",
                "/dashboard/user-ranking",
                "/ai/usage/**"
            ).hasAnyAuthority("ROLE_admin", "ROLE_system_admin")
            // 放行接口 - 认证相关
            .antMatchers(
                "/auth/login",
                "/auth/register",
                "/auth/email-code/send",
                "/auth/email/register",
                "/auth/activate",
                "/auth/password/reset-code/send",
                "/auth/password/reset",
                "/captcha/**"
            ).permitAll()
            // 放行接口 - API文档
            .antMatchers(
                "/doc.html",
                "/webjars/**",
                "/swagger-resources/**",
                "/v2/api-docs/**",
                "/v3/api-docs/**"
            ).permitAll()
            // 放行接口 - 容器健康检查
            .antMatchers("/actuator/health").permitAll()
            // 放行接口 - 小程序公开查询API（游客可读）
            // 注意：私有写接口（/miniprogram/note/**、/miniprogram/like/**、/miniprogram/feedback/**）
            //       已移出白名单，统一走 anyRequest().authenticated()
            .antMatchers(
                "/miniprogram/login",
                "/miniprogram/stages",
                "/miniprogram/majors",
                "/miniprogram/subjects",
                "/miniprogram/cards",
                "/miniprogram/cards/**",
                "/miniprogram/progress",
                "/miniprogram/stats",
                "/miniprogram/subjects/**/stats",
                "/miniprogram/review",
                "/miniprogram/recommend",
                "/miniprogram/sprint-config",
                "/miniprogram/study-history/**"
            ).permitAll()
            // 小程序评论/回复只读接口（游客可读）；提交/删除/点赞等写接口需登录
            .antMatchers(HttpMethod.GET,
                "/miniprogram/comment/**",
                "/miniprogram/reply/**"
            ).permitAll()
            // 小程序简易复习：小程序端未带token，临时保留公开（Phase4 客户端补 needAuth）
            .antMatchers("/learning/review/simple").permitAll()
            // v1.6 章节树、v6.7 卡片扩展资料与 v7.2 题卡关联只读查询：游客可读公共内容，登录态自动聚合个人数据
            .antMatchers(HttpMethod.GET,
                "/chapter/tree",
                "/card/*/resources",
                "/learning/questions/by-card/*",
                "/learning/questions/sources",
                "/learning/questions/card-counts",
                "/learning/questions/card-exam-meta",
                "/learning/questions/*/related"
            ).permitAll()
            // 其他请求需要认证（含用户私有读写、学习/激励/看板接口）
            .anyRequest().authenticated()
            .and()
            // 未认证/Token过期统一返回 401
            .exceptionHandling().authenticationEntryPoint(jwtAuthenticationEntryPoint)
            .and()
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            .formLogin().disable()
            .httpBasic().disable();

        return http.build();
    }

}
