package com.sprint.mission.sb15monewteam02.interest.ontology;

import java.util.List;

// 온톨로지 트리 내 개별 주제/키워드 노드 (불변)
public record TopicNode(
        String id,
        String name,
        int depth,
        String parentId,
        List<String> childIds,
        List<String> aliases,
        List<String> displayKeywords
) {
    public TopicNode {
        childIds = List.copyOf(childIds);
        aliases = List.copyOf(aliases);
        displayKeywords = List.copyOf(displayKeywords);
    }
}
