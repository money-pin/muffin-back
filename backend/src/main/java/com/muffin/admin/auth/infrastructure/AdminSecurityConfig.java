package com.muffin.admin.auth.infrastructure;

import com.muffin.admin.auth.domain.AdminRepository;
import com.muffin.global.apiPayload.handler.ApiAccessDeniedHandler;
import com.muffin.global.apiPayload.handler.ApiAuthenticationEntryPoint;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * {@code /api/admin/**} 전용 보안 체인. 회원용 체인({@code SecurityConfig})보다 먼저 매칭되어야 회원 토큰으로 관리자 API에
 * 들어올 수 없다.
 *
 * <p>관리자 웹은 Vercel rewrite로 같은 출처에서 호출하므로 CORS를 열지 않는다.
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequiredArgsConstructor
public class AdminSecurityConfig {

    private final AdminJwtProvider adminJwtProvider;
    private final AdminRepository adminRepository;
    private final ApiAuthenticationEntryPoint apiAuthenticationEntryPoint;
    private final ApiAccessDeniedHandler apiAccessDeniedHandler;

    @Bean
    @Order(1)
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/admin/**")
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers("/api/admin/auth/login", "/api/admin/auth/reissue")
                        .permitAll()
                        .anyRequest()
                        .hasRole("ADMIN"))
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(apiAuthenticationEntryPoint)
                        .accessDeniedHandler(apiAccessDeniedHandler))
                .addFilterBefore(
                        new AdminJwtAuthFilter(adminJwtProvider, adminRepository),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
