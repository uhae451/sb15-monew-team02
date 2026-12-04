package com.sprint.mission.sb15monewteam02.user.security;

import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.UUID;
import java.util.function.Supplier;

// /api/** 접근 규칙 (#70)
// 1) 토큰으로 인증된 요청이어야 한다 (아니면 401)
// 2) Monew-Request-User-ID 헤더가 있으면 토큰 사용자와 같아야 한다 (아니면 403)
// 3) 경로에 {userId}가 있으면 토큰 사용자와 같아야 한다 (아니면 403)
public class RequestUserAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {
    private static final String REQUEST_USER_HEADER = "Monew-Request-User-ID";

    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
                                         RequestAuthorizationContext context) {
        Authentication auth = authentication.get();
        if (!trustResolver.isAuthenticated(auth)) {
            return new AuthorizationDecision(false);   // 익명 → Security가 401(EntryPoint)로 응답
        }
        String tokenUserId = auth.getName();           // 필터가 넣은 userId(UUID)의 문자열
        String headerUserId = context.getRequest().getHeader(REQUEST_USER_HEADER);
        String pathUserId = context.getVariables().get("userId");
        return new AuthorizationDecision(sameUser(headerUserId, tokenUserId) && sameUser(pathUserId, tokenUserId));
    }

    // 값이 없으면 검사하지 않고, 있으면 같은 UUID여야 한다 (대소문자 차이는 같은 값으로 본다)
    private boolean sameUser(String value, String tokenUserId) {
        if (value == null) {
            return true;
        }
        try {
            return UUID.fromString(value).toString().equals(tokenUserId);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
