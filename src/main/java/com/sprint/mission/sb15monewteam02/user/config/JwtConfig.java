package com.sprint.mission.sb15monewteam02.user.config;

import com.sprint.mission.sb15monewteam02.user.security.JwtProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

@Configuration
public class JwtConfig {
    @Bean
    public JwtProvider jwtProvider(@Value("${jwt.secret}") String secret,
                                   @Value("${jwt.access-ttl:30m}") Duration accessTtl,
                                   @Value("${jwt.refresh-ttl:7d}") Duration refreshTtl) {
        return new JwtProvider(secret, accessTtl, refreshTtl, Clock.systemUTC());
    }
}