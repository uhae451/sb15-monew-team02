package com.sprint.mission.sb15monewteam02.user.security;


import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

// Authorization: Bearer <Access Token>을 검증해 "이 요청을 보낸 사용자"를 SecurityContext에 넣는다 (#70)
// @Component를 붙이지 않는다: 붙이면 서블릿 필터로 자동 등록되어 SecurityConfig 밖에서도 실행된다
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;

    public JwtAuthenticationFilter(JwtProvider jwtProvider) {
        this.jwtProvider = jwtProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            try {
                UUID userId = jwtProvider.parseAccessToken(token);
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
                SecurityContextHolder.setContext(context);
            } catch (InvalidTokenException e) {
                // 여기서 막지 않는다: 인증 없이 넘기면 보호 경로는 401, 허용 경로(로그인 등)는 그대로 통과
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }

    // "Bearer " 뒤의 토큰만 꺼낸다 (형식이 다르거나 비어 있으면 null)
    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}