package com.sprint.mission.sb15monewteam02.useractivity.repository;

import com.sprint.mission.sb15monewteam02.useractivity.document.UserActivity;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.UUID;

public interface UserActivityRepository extends MongoRepository<UserActivity, UUID> {
}