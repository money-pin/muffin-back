package com.muffin.admin.auth.infrastructure;

import com.muffin.admin.auth.domain.AdminRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 관리자 토큰만 인증한다. 비활성화된 관리자는 토큰이 아직 유효해도 거부한다.
 *
 * <p>빈으로 등록하면 스프링 부트가 모든 요청에 걸리는 서블릿 필터로도 등록하므로, {@link AdminSecurityConfig}에서 직접 만든다.
 */
@RequiredArgsConstructor
class AdminJwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final List<SimpleGrantedAuthority> AUTHORITIES = List.of(new SimpleGrantedAuthority("ROLE_ADMIN"));

    private final AdminJwtProvider adminJwtProvider;
    private final AdminRepository adminRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            adminJwtProvider
                    .parseAccessToken(header.substring(BEARER_PREFIX.length()))
                    .filter(adminRepository::existsByIdAndEnabledTrue)
                    .ifPresent(adminId -> SecurityContextHolder.getContext()
                            .setAuthentication(
                                    UsernamePasswordAuthenticationToken.authenticated(adminId, null, AUTHORITIES)));
        }
        filterChain.doFilter(request, response);
    }
}
