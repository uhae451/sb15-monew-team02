package com.sprint.mission.sb15monewteam02.user.controller;

import com.sprint.mission.sb15monewteam02.user.dto.*;
import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import com.sprint.mission.sb15monewteam02.user.service.AuthService;
import com.sprint.mission.sb15monewteam02.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.UUID;
import com.sprint.mission.sb15monewteam02.user.service.ProfileImage;
import com.sprint.mission.sb15monewteam02.user.service.ProfileImageService;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private static final String REFRESH_COOKIE = "refresh_token";
    private static final String REFRESH_COOKIE_PATH = "/api/users";
    private final AuthService authService;
    private final JwtProvider jwtProvider;
    private final UserService userService;
    private final ProfileImageService profileImageService;
    // HTTPS에서만 쿠키 전송. HTTP로만 띄우는 환경이면 JWT_COOKIESECURE=false 로 끈다
    @Value("${jwt.cookie-secure:true}")
    private boolean cookieSecure;

    //회원 가입 api
    @PostMapping
    public ResponseEntity<UserDto> create(@Valid @RequestBody UserCreateRequest request){
        UserDto user = userService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }
    //로그인 api: 본문에 Access Token, 쿠키에 Refresh Token
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody UserLoginRequest request) {
        return withRefreshCookie(authService.login(request));
    }
    //토큰 재발급 api: 쿠키의 Refresh Token으로 새 Access·Refresh 발급 (회전)
    // required = false: 쿠키가 없을 때 500(MissingRequestCookieException) 대신 AuthService가 401로 처리
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        return withRefreshCookie(authService.refresh(refreshToken));
    }
    //로그아웃 api: 서버의 Refresh Token 폐기 + 브라우저 쿠키 삭제
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
                .build();
    }
    //사용자 정보 수정 api
    @PatchMapping("/{userId}")
    public ResponseEntity<UserDto> update(@PathVariable UUID userId,
                                          @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.update(userId, request));
    }
    //사용자 논리 삭제 api
    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> softDelete(@PathVariable UUID userId) {
        userService.softDelete(userId);
        return ResponseEntity.noContent().build();
    }
    //사용자 물리 삭제 api
    @DeleteMapping("/{userId}/hard")
    public ResponseEntity<Void> hardDelete(@PathVariable UUID userId) {
        userService.hardDelete(userId);
        return ResponseEntity.noContent().build();
    }
    private ResponseEntity<AuthResponse> withRefreshCookie(AuthResult result) {
        ResponseCookie cookie = refreshCookie(result.refreshToken(), jwtProvider.getRefreshTtl());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(AuthResponse.from(result));
    }
    //프로필 이미지 업로드·교체 api (#86)
    // required = false: image 파트가 없으면 null로 받아 서비스가 400(USR_005)으로 처리한다
    @PutMapping(value = "/{userId}/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserDto> uploadProfileImage(
            @PathVariable UUID userId,
            @RequestParam(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(profileImageService.upload(userId, image));
    }
    //프로필 이미지 삭제 api (#86)
    @DeleteMapping("/{userId}/profile-image")
    public ResponseEntity<Void> deleteProfileImage(@PathVariable UUID userId) {
        profileImageService.delete(userId);
        return ResponseEntity.noContent().build();
    }
    //프로필 이미지 조회 api (#86): JSON이 아니라 이미지 바이트를 그대로 내려준다 (<img src>로 바로 사용)
    // 업로드마다 URL(?v=)이 바뀌므로 1년 캐시해도 예전 사진이 보이지 않는다
    @GetMapping("/{userId}/profile-image")
    public ResponseEntity<byte[]> getProfileImage(@PathVariable UUID userId) {
        ProfileImage image = profileImageService.load(userId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .header(HttpHeaders.CACHE_CONTROL, "max-age=31536000, public, immutable")
                .body(image.bytes());
    }

    // 삭제할 때도 이름·Path가 같아야 브라우저가 같은 쿠키로 보고 지운다
    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)          // JS에서 읽을 수 없게 (XSS로 탈취 방지)
                .secure(cookieSecure)
                .sameSite("Strict")      // 다른 사이트에서 시작된 요청에는 안 실림 (CSRF 방지)
                .path(REFRESH_COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
