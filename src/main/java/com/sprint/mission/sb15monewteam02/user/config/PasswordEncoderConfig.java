package com.sprint.mission.sb15monewteam02.user.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordEncoderConfig {
    // 비밀번호 해시용 BCrypt, cost 10 (0.5 vCPU에서 로그인 1회 약 112ms, cost 12는 495ms. 근거: ADR-001)
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}