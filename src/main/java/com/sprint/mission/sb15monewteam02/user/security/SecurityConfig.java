package com.sprint.mission.sb15monewteam02.user.security;


import com.sprint.mission.sb15monewteam02.common.exception.ForbiddenException;
import com.sprint.mission.sb15monewteam02.common.exception.InvalidTokenException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

// JWT 인증 규칙 (#70)
// user.config가 아니라 여기 둔다: PasswordEncoderConfigTest가 user.config 패키지를 단순 컨텍스트로 스캔하기 때문
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtProvider jwtProvider,
            // 401·403도 GlobalExceptionHandler가 ErrorResponse(code, message)로 응답하게 넘긴다
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        RequestUserAuthorizationManager requestUser = new RequestUserAuthorizationManager();

        http
                // 쿠키가 아니라 Authorization 헤더로 인증하므로 CSRF 토큰이 필요 없다
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // 세션을 만들지 않고 매 요청을 토큰으로 인증
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST,
                                "/api/users", "/api/users/login", "/api/users/refresh", "/api/users/logout").permitAll()
                        // 프로필 이미지 보기는 토큰 없이 허용: <img> 태그는 Authorization 헤더를 못 붙인다 (#86)
                        .requestMatchers(HttpMethod.GET, "/api/users/{userId}/profile-image").permitAll()
                        .requestMatchers("/api/users/{userId}", "/api/users/{userId}/hard",
                                "/api/users/{userId}/profile-image",
                                "/api/user-activities/{userId}").access(requestUser)
                        .requestMatchers("/api/**").access(requestUser)
                        // 프론트 정적 파일·Swagger·actuator 등 /api 밖은 그대로 연다
                        .anyRequest().permitAll())
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, e) ->
                                exceptionResolver.resolveException(request, response, null, new InvalidTokenException()))
                        .accessDeniedHandler((request, response, e) ->
                                exceptionResolver.resolveException(request, response, null, new ForbiddenException())))
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}