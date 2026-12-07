package com.sprint.mission.sb15monewteam02.interest.entity;

import com.sprint.mission.sb15monewteam02.common.exception.InterestForbiddenException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestKeywordEmptyException;
import com.sprint.mission.sb15monewteam02.common.exception.InterestNameBlankException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "interests")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Interest {

    @Id
    // id 타입 UUID: API 명세서 참고
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private long subscriberCount;

    @ElementCollection
    // 한 칸에 여러 값을 넣을 수 없어서 별도 테이블 생성
    @CollectionTable(name = "interest_keywords")
    // 키워드는 여러개를 가질 수 있다: 요구사항
    @Column(name = "keyword", nullable = false)
    private List<String> keywords = new ArrayList<>();

    // 등록한 사용자 id (User는 다른 도메인이라 엔티티 대신 id로만 참조, 응답에는 노출하지 않음)
    // null이면 등록자를 알 수 없는 관심사(기능 도입 전 데이터·테스트 데이터 등)로, 누구나 수정·삭제할 수 있다.
    @Column(name = "created_by", updatable = false)
    private UUID createdBy;

    private Interest(String name, List<String> keywords, UUID createdBy) {
        this.name = name;
        this.createdBy = createdBy;
        // 전달받은 리스트를 그대로 대입하지 않고, 내용만 복사해서 대입
        this.keywords.addAll(keywords);
    }

    // 키워드 검증
    private static void validateKeywords(List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            throw new InterestKeywordEmptyException();
        }
    }

    // 관심사 생성 (등록자 기록)
    public static Interest create(String name, List<String> keywords, UUID createdBy) {
        if (name == null || name.isBlank()) {
            throw new InterestNameBlankException();
        }
        validateKeywords(keywords);
        // 앞뒤 공백은 제거하고 저장 (" 주식 " → "주식")
        return new Interest(name.strip(), keywords, createdBy);
    }

    // 등록자 없이 생성: 다른 도메인 테스트 데이터 등에서 사용. 이렇게 만든 관심사는 누구나 수정·삭제할 수 있다.
    public static Interest create(String name, List<String> keywords) {
        return create(name, keywords, null);
    }

    // 수정·삭제 권한 검증: 등록자가 있으면 본인만 가능, 등록자가 없으면 누구나 가능
    public void validateModifiableBy(UUID requestUserId) {
        if (!isModifiableBy(requestUserId)) {
            throw new InterestForbiddenException();
        }
    }

    public boolean isModifiableBy(UUID requestUserId) {
        return createdBy == null || Objects.equals(createdBy, requestUserId);
    }

    // 관심사 수정
    public void updateKeywords(List<String> newKeywords) {
        validateKeywords(newKeywords);

        // 기존 리스트 초기화 후 새 키워드로 교체
        this.keywords.clear();
        this.keywords.addAll(newKeywords);
    }

    // 조회용 키워드 목록: 외부에서 수정하지 못하도록 복사본 반환
    public List<String> getKeywords() {
        return List.copyOf(keywords);
    }
}