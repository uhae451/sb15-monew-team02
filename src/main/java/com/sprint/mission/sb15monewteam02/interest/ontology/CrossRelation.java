package com.sprint.mission.sb15monewteam02.interest.ontology;

// 대주제·중주제 간 양방향 교차 연관 간선
public record CrossRelation(
        String targetNodeId,
        double weight
) {
}
