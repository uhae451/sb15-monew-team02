package com.sprint.mission.sb15monewteam02.useractivity.controller;


import com.sprint.mission.sb15monewteam02.useractivity.dto.UserActivityDto;
import com.sprint.mission.sb15monewteam02.useractivity.service.UserActivityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/user-activities")
@RequiredArgsConstructor
public class UserActivityController {

    private final UserActivityService userActivityService;

    // 사용자 활동 내역 조회 api
    @GetMapping("/{userId}")
    public ResponseEntity<UserActivityDto> find(@PathVariable UUID userId) {
        return ResponseEntity.ok(userActivityService.findByUserId(userId));
    }
}