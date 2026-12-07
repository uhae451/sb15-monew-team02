package com.sprint.mission.sb15monewteam02.lounge.dto;

import com.sprint.mission.sb15monewteam02.lounge.entity.Lounge;
import java.util.UUID;

public record LoungeTagResponse(UUID id, String name) {

  public static LoungeTagResponse from(Lounge lounge) {
    return new LoungeTagResponse(lounge.getId(), lounge.getName());
  }
}
