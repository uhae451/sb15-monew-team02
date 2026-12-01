# 2조 - 모뉴 (MONEW)

**관심사 기반 뉴스 수집 및 정보 공유 서비스**

모뉴는 여러 언론사와 뉴스 API에서 기사를 수집하고, 사용자가 구독하는 관심사에 맞는 뉴스를 제공합니다. 사용자는 뉴스를 검색하고 댓글과 좋아요를 통해 다른 사용자와 의견을 나눌 수 있습니다.

PostgreSQL과 MongoDB를 활용해 서비스 데이터와 사용자 활동 내역을 관리하고, AWS S3 기반 기사 백업 및 복구 기능을 통해 데이터 안정성을 확보하는 것을 목표로 합니다.

- 프로젝트 주제: MongoDB 및 PostgreSQL 백업 및 복구 시스템
- 프로젝트 기간: 2026.11.20 ~ 2026.12.10
- 개발 인원: 백엔드 개발자 5명

## 주요 기능

| 기능 | 설명 |
| --- | --- |
| 사용자 관리 | 회원가입, 로그인, 사용자 정보 수정 및 삭제 |
| 관심사 및 구독 | 관심사와 키워드 관리, 관심사 구독 및 취소 |
| 뉴스 수집 | 네이버 뉴스 API 및 RSS 기반 뉴스 수집, 관심사 키워드 매칭, 중복 저장 방지 |
| 뉴스 기사 관리 | 기사 검색, 필터링, 정렬, 커서 페이지네이션, 상세 조회 및 조회수 관리 |
| 댓글 및 좋아요 | 기사에 대한 댓글 작성 및 의견 공유 |
| 사용자 활동 내역 | MongoDB 기반 사용자 활동 내역 관리 및 조회 |
| 알림 | 관심사 관련 신규 기사 및 사용자 활동 알림 |
| 백업 및 복구 | AWS S3 기반 기사 백업과 날짜별 유실 데이터 복구 |

위 기능은 팀의 전체 개발 범위입니다. 도메인 간 연동 및 배포 검증은 진행 중입니다.

## 팀원 구성

| 팀원 | GitHub | 담당 영역 |
| --- | --- | --- |
| 미기입 | — | 사용자 및 사용자 활동 내역 |
| 미기입 | — | 관심사 및 구독 |
| 최주영 | [ohkr1123-commits](https://github.com/ohkr1123-commits) | 뉴스 기사 및 뉴스 수집 |
| 최태민 | [ctm0522](https://github.com/ctm0522) | 댓글 및 좋아요 |
| 김현수 | [uhae451](https://github.com/uhae451) | 알림 및 기사 백업·복구 |

## 기술 스택

| 구분 | 기술 |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 4.1.2, Spring Web MVC |
| Database & ORM | PostgreSQL 16, Spring Data JPA, MongoDB, Spring Data MongoDB |
| Batch & Scheduling | Spring Batch, Spring Scheduler |
| Monitoring | Spring Boot Actuator, Micrometer |
| External API | Naver News API, RSS, RestClient, ROME 2.1.0 |
| API Documentation | springdoc-openapi, Swagger UI |
| Test | JUnit, Mockito |
| Frontend | React, TypeScript, Vite (제공 프론트엔드) |
| Infrastructure | Docker, Docker Compose |
| Storage & Deployment | AWS S3, AWS ECS, GitHub Actions (팀 개발·배포 목표) |
| Collaboration | Git, GitHub, Notion |

## 시스템 아키텍처

다음은 프로젝트의 목표 아키텍처입니다. PostgreSQL 기반 기사 관리와 뉴스 수집 배치를 구현했으며, MongoDB 활동 내역 및 S3 백업·복구를 포함한 전체 연동은 팀 개발 범위에 포함됩니다.

```mermaid
flowchart TD
    U[사용자] --> FE[React Frontend]
    FE --> API[Spring Boot REST API]
    API --> S[Service]
    S --> JPA[Spring Data JPA]
    JPA --> PG[(PostgreSQL)]
    S -. 활동 내역 .-> MG[(MongoDB)]
    SCH[Spring Scheduler] --> JOB[Spring Batch]
    JOB --> NC[뉴스 수집 서비스]
    NC --> NAVER[Naver News API]
    NC --> RSS[언론사 RSS]
    NC --> S
    JOB --> PG
    JOB --> MON[Actuator / Micrometer]
    PG -. 기사 백업 및 복구 .-> BK[백업·복구 서비스]
    BK -.-> S3[(AWS S3)]
```

## 핵심 기능 및 기술 설계

### 뉴스 수집 및 자동화

관심사에 등록된 키워드를 기반으로 외부 뉴스 데이터를 수집하고, 일치하는 기사만 PostgreSQL에 저장합니다.

| 수집 출처 | 수집 방식 |
| --- | --- |
| 네이버 뉴스 | Naver News API / RestClient |
| 한국경제 | RSS / ROME |
| 조선일보 | RSS / ROME |
| 연합뉴스TV | RSS / ROME (서비스 출처명: 연합뉴스) |

```mermaid
flowchart TD
    A[Spring Scheduler - 매시간 실행] --> B[newsCollectionJob]
    B --> C[newsCollectionStep / Tasklet]
    C --> D[NewsInterestReader]
    D --> E[InterestRepository]
    E --> F[NewsCollectionService]
    F --> G[NaverNewsClient]
    F --> H[RssNewsClient]
    G --> I[NewsArticleMapper]
    H --> I
    I --> J[NewsKeywordFilter]
    J --> K[ArticleService]
    K --> L[(PostgreSQL)]
    B --> M[Batch 실행 이력]
    B --> N[Actuator 메트릭]
```

- **자동 수집:** Spring Scheduler가 매시간 Spring Batch Job을 실행하도록 구성합니다. 시간 단위 Job Parameter로 동일 시간대의 실행을 식별합니다.
- **데이터 표준화:** 네이버 API와 RSS에서 받은 서로 다른 데이터를 공통 기사 DTO로 변환합니다.
- **관심사 매칭:** 기사 제목 및 요약과 관심사 키워드를 비교하여 일치하는 기사를 선별합니다.
- **중복 방지:** 원본 기사 URL의 유일성 제약조건을 적용하고, 이미 저장된 기사에는 새롭게 일치한 관심사를 병합합니다.
- **장애 대응:** 출처별·기사별 실패를 분리하고 로그를 기록합니다. 전체 수집 또는 저장 실패는 예외로 처리하며, 동시 등록 시 발생하는 중복 URL 충돌은 재시도를 통해 처리합니다.
- **실행 이력:** Spring Batch JDBC 메타데이터에 Job과 Step의 실행 상태를 관리하도록 구성합니다.

Scheduler는 기본 설정에서 비활성화되어 있으며, 외부 API 이용 조건 및 전체 연동 검증 후 활성화합니다.

### 기사 조회 및 데이터 정합성

기사 조회 API는 키워드, 관심사, 출처, 발행일을 기준으로 검색하고 발행일·조회수·댓글수 순으로 정렬할 수 있습니다.

- 커서 기반 페이지네이션과 UUID 보조 정렬을 통해 다음 페이지의 조회 기준을 유지합니다.
- 사용자별 기사 조회 기록을 저장하고, 동일 사용자의 중복 조회수 증가를 방지합니다.
- 논리 삭제된 기사의 재수집을 방지하고, 물리 삭제 시 기사 조회 기록과 관심사 연결 정보를 정리합니다.
- DB 유일성 제약조건, 비관적 락, 트랜잭션을 활용하여 중복 등록 및 동시 수정에 따른 데이터 불일치를 방지하도록 설계합니다.

댓글이 연결된 기사의 물리 삭제 정책은 댓글 도메인과의 연동이 필요합니다.

### 배치 모니터링

Spring Boot Actuator와 Micrometer를 이용하여 뉴스 수집 Job의 실행 횟수와 처리 결과를 확인할 수 있도록 구성합니다.

| 메트릭 | 설명 |
| --- | --- |
| `news.collection.execution` | 배치 실행 횟수 |
| `news.collection.success` | 배치 성공 횟수 |
| `news.collection.failure` | 배치 실패 횟수 |
| `news.collection.saved` | 신규 저장 기사 수 |
| `news.collection.duration` | 배치 실행 소요 시간 |

- 서버 상태: `/actuator/health`
- 메트릭 목록: `/actuator/metrics`
- 개별 메트릭: `/actuator/metrics/{metricName}`

Actuator의 메트릭과 PostgreSQL의 Batch 실행 이력을 함께 활용하도록 설계합니다. 메트릭은 애플리케이션 재시작 시 초기화될 수 있습니다.

## API 명세

REST API를 기반으로 프론트엔드와 백엔드 간 데이터를 교환합니다.
각 도메인별 Controller를 구성하고 DTO를 통해 요청 및 응답 데이터를 관리합니다.

### 공통 API 규격

| 항목 | 내용 |
| --- | --- |
| Base URL | `http://localhost:8080` |
| API Prefix | `/api` |
| 데이터 형식 | JSON |
| 리소스 식별자 | UUID |
| 사용자 식별 헤더 | `Monew-Request-User-ID` |
| 페이지네이션 | Cursor 기반 페이지네이션 |
| API 문서 | Swagger UI / OpenAPI |

### 1. 사용자 관리 API (5개)

<details>
<summary>사용자 관리 API 상세 명세</summary>

| Method | Endpoint | 설명 | 성공 응답 |
| --- | --- | --- | --- |
| POST | `/api/users` | 회원가입 | 201 |
| POST | `/api/users/login` | 로그인 | 200 |
| PATCH | `/api/users/{userId}` | 사용자 닉네임 수정 | 200 |
| DELETE | `/api/users/{userId}` | 사용자 논리 삭제 | 204 |
| DELETE | `/api/users/{userId}/hard` | 사용자 물리 삭제 | 204 |

#### 주요 요청 데이터

| 기능 | Request Body |
| --- | --- |
| 회원가입 | `email`, `nickname`, `password` |
| 로그인 | `email`, `password` |
| 사용자 수정 | `nickname` |

- 이메일 형식 및 중복 가입 검증
- 닉네임 2~20자
- 회원가입 비밀번호 8~100자
- 사용자 논리 삭제 및 물리 삭제 지원

</details>

### 2. 관심사 및 구독 API (6개)

<details>
<summary>관심사 및 구독 API 상세 명세</summary>

| Method | Endpoint | 설명 | 성공 응답 |
| --- | --- | --- | --- |
| GET | `/api/interests` | 관심사 목록 조회 및 검색 | 200 |
| POST | `/api/interests` | 관심사 등록 | 201 |
| PATCH | `/api/interests/{interestId}` | 관심사 키워드 수정 | 200 |
| DELETE | `/api/interests/{interestId}` | 관심사 삭제 | 204 |
| POST | `/api/interests/{interestId}/subscriptions` | 관심사 구독 | 200 |
| DELETE | `/api/interests/{interestId}/subscriptions` | 관심사 구독 취소 | 200 |

#### 관심사 검색 파라미터

| Parameter | 설명 | 기본값 |
| --- | --- | --- |
| keyword | 검색 키워드 | - |
| orderBy | name, subscriberCount | name |
| direction | ASC, DESC | ASC |
| cursor | 다음 페이지 조회 기준 | - |
| after | 보조 페이지네이션 기준 UUID | - |
| limit | 페이지당 조회 개수 | 20 |

#### 주요 요청 데이터

| 기능 | Request Body |
| --- | --- |
| 관심사 등록 | `name`, `keywords` |
| 관심사 수정 | `keywords` |

- 관심사 이름 및 키워드 관리
- 중복 구독 방지
- 구독 및 구독 취소 시 사용자 식별 헤더 필수
- 목록 조회 시 사용자 식별 헤더 선택 사항
- 사용자별 구독 여부 및 구독자 수 제공

</details>

### 3. 뉴스 기사 관리 및 복구 API (7개)

<details>
<summary>뉴스 기사 API 상세 명세</summary>

| Method | Endpoint | 설명 | 성공 응답 |
| --- | --- | --- | --- |
| GET | `/api/articles` | 기사 목록 조회 및 검색 | 200 |
| GET | `/api/articles/{articleId}` | 기사 상세 조회 | 200 |
| GET | `/api/articles/sources` | 뉴스 출처 목록 조회 | 200 |
| POST | `/api/articles/{articleId}/article-views` | 기사 조회 기록 등록 | 200 |
| DELETE | `/api/articles/{articleId}` | 기사 논리 삭제 | 204 |
| DELETE | `/api/articles/{articleId}/hard` | 기사 물리 삭제 | 204 |
| GET | `/api/articles/restore` | 날짜별 유실 기사 복구 | 200 |

#### 뉴스 기사 검색 파라미터

| Parameter | 설명 | 기본값 |
| --- | --- | --- |
| keyword | 기사 검색 키워드 | - |
| interestId | 관심사 UUID | - |
| sourceIn | 뉴스 출처 필터 | - |
| publishDateFrom | 기사 발행일 검색 시작 | - |
| publishDateTo | 기사 발행일 검색 종료 | - |
| orderBy | publishDate, viewCount, commentCount | publishDate |
| direction | ASC, DESC | DESC |
| cursor | 다음 페이지 조회 기준 | - |
| after | 보조 페이지네이션 기준 | - |
| limit | 페이지당 조회 개수 | 10 |

#### 뉴스 기사 복구 파라미터

| Parameter | 설명 |
| --- | --- |
| from | 복구 대상 시작 날짜 |
| to | 복구 대상 종료 날짜 |

요청 예시:

```http
GET /api/articles/restore?from=2026-11-20&to=2026-11-30
```

복구 응답 필드:

| Field | 설명 |
| --- | --- |
| restoreDate | 복구 실행 시각 |
| restoredArticleIds | 복구된 기사 UUID 목록 |
| restoredArticleCount | 복구된 기사 개수 |

- 관심사, 출처, 키워드 및 발행일 기반 검색
- 커서 기반 페이지네이션 지원
- 사용자별 중복 조회수 증가 방지
- 기사 논리 삭제 및 물리 삭제 지원
- 원본 기사 URL 기반 중복 저장 및 복구 방지
- 로컬 JSON 백업 데이터를 이용한 유실 기사 복구
- 기사 목록, 상세 조회 및 조회 기록 등록 시 사용자 식별 헤더 필수

기사 복구 기능은 현재 로컬 저장소를 기반으로 동작하며,
AWS S3 연동은 추후 진행합니다.

</details>

### 4. 댓글 및 좋아요 API (7개)

<details>
<summary>댓글 및 좋아요 API 상세 명세</summary>

| Method | Endpoint | 설명 | 성공 응답 |
| --- | --- | --- | --- |
| GET | `/api/comments` | 댓글 목록 조회 | 200 |
| POST | `/api/comments` | 댓글 등록 | 201 |
| PATCH | `/api/comments/{commentId}` | 댓글 수정 | 200 |
| DELETE | `/api/comments/{commentId}` | 댓글 논리 삭제 | 204 |
| DELETE | `/api/comments/{commentId}/hard` | 댓글 물리 삭제 | 204 |
| POST | `/api/comments/{commentId}/comment-likes` | 댓글 좋아요 등록 | 200 |
| DELETE | `/api/comments/{commentId}/comment-likes` | 댓글 좋아요 취소 | 200 |

#### 댓글 검색 파라미터

| Parameter | 설명 | 기본값 |
| --- | --- | --- |
| articleId | 기사 UUID | - |
| orderBy | createdAt, likeCount | createdAt |
| direction | ASC, DESC | DESC |
| cursor | 다음 페이지 조회 기준 | - |
| after | 보조 페이지네이션 기준 | - |
| limit | 조회 개수 (1~100) | 50 |

#### 주요 요청 데이터

| 기능 | Request Body |
| --- | --- |
| 댓글 등록 | `articleId`, `userId`, `content` |
| 댓글 수정 | `content` |

- 댓글 내용 최대 500자
- 작성자 본인의 댓글 수정
- 사용자별 중복 좋아요 방지
- 댓글 물리 삭제 시 관련 좋아요 데이터 정리
- 댓글 목록 조회, 수정, 좋아요 등록 및 취소 시
  사용자 식별 헤더 필수

</details>

### 5. 알림 관리 API (3개)

<details>
<summary>알림 관리 API 상세 명세</summary>

| Method | Endpoint | 설명 | 성공 응답 |
| --- | --- | --- | --- |
| GET | `/api/notifications` | 미확인 알림 목록 조회 | 200 |
| PATCH | `/api/notifications` | 전체 알림 확인 | 200 |
| PATCH | `/api/notifications/{notificationId}` | 개별 알림 확인 | 200 |

#### 알림 조회 파라미터

| Parameter | 설명 | 필수 여부 |
| --- | --- | --- |
| cursor | 다음 페이지 조회 기준 | 선택 |
| after | 보조 조회 기준 시각 | 선택 |
| limit | 조회 개수 (1~100) | 필수 |

- 구독 중인 관심사의 신규 기사 알림
- 작성한 댓글의 좋아요 알림
- 미확인 알림 최신순 조회
- 개별 및 전체 알림 확인
- 확인 후 일정 기간이 지난 알림 자동 정리
- 모든 알림 API에 사용자 식별 헤더 필수

</details>

### 6. 사용자 활동 내역 API (1개)

<details>
<summary>사용자 활동 내역 API 상세 명세</summary>

| Method | Endpoint | 설명 | 구현 상태 |
| --- | --- | --- | --- |
| GET | `/api/user-activities/{userId}` | 사용자 활동 내역 조회 | 개발 진행 |

MongoDB를 기반으로 다음 사용자 활동 내역을 관리할 예정입니다.

- 사용자 기본 정보
- 관심사 구독 내역
- 기사 조회 내역
- 댓글 작성 내역
- 댓글 좋아요 내역

현재 프론트엔드 API 호출 구조와 MongoDB 연결 환경이
구성되어 있으며, 백엔드 API 구현 완료 후 상세 명세를 반영합니다.

</details>

### 7. 공통 페이지네이션 응답

기사, 관심사, 댓글 및 알림 목록 조회에는
커서 기반 페이지네이션을 사용합니다.

| Field | 설명 |
| --- | --- |
| content | 조회된 데이터 목록 |
| nextCursor | 다음 페이지 조회 커서 |
| nextAfter | 다음 페이지 보조 조회 기준 |
| size | 응답 페이지 크기 |
| totalElements | 전체 데이터 개수 |
| hasNext | 다음 페이지 존재 여부 |

### 8. 모니터링 API

Spring Boot Actuator를 활용하여 애플리케이션 상태와
뉴스 수집 관련 메트릭을 확인합니다.

| Method | Endpoint | 설명 |
| --- | --- | --- |
| GET | `/actuator/health` | 애플리케이션 상태 확인 |
| GET | `/actuator/metrics` | 메트릭 목록 조회 |
| GET | `/actuator/metrics/{metricName}` | 개별 메트릭 조회 |

### 9. API 문서 및 테스트

| 구분 | 주소 |
| --- | --- |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Frontend | http://localhost:8080 |
| Actuator Health | http://localhost:8080/actuator/health |

Swagger UI와 Postman을 활용하여 REST API의 요청,
응답 및 예외 처리 결과를 검증합니다.

JUnit, Mockito 및 MockMvc를 활용하여
Controller, Service, Repository의 동작을 검증합니다.

서버 실행 후 [Swagger UI](http://localhost:8080/swagger-ui/index.html)에서 실제 등록된 API의 상세 요청·응답 명세를 확인할 수 있습니다.

## 데이터베이스 설계 (ERD)

PostgreSQL을 기반으로 사용자, 관심사, 구독, 뉴스 기사,
댓글, 좋아요, 알림 데이터를 관리합니다.

각 도메인의 책임을 분리하고, 동일 도메인 내부에서는
JPA 연관관계를 활용하며, 다른 도메인 간에는 UUID 기반의
논리적 참조 방식을 사용합니다.

### 1. 서비스 통합 ERD

```mermaid
erDiagram
    USERS ||..o{ SUBSCRIPTIONS : "구독 - 논리적 참조"
    USERS ||..o{ ARTICLE_VIEWS : "조회 - 논리적 참조"
    USERS ||..o{ COMMENTS : "작성 - 논리적 참조"
    USERS ||..o{ COMMENT_LIKES : "좋아요 - 논리적 참조"
    USERS ||..o{ NOTIFICATIONS : "수신 - 논리적 참조"

    INTERESTS ||..o{ INTEREST_KEYWORDS : "키워드 FK"
    INTERESTS ||..o{ SUBSCRIPTIONS : "구독 FK"
    INTERESTS ||..o{ ARTICLE_INTERESTS : "관심사 연결 - 논리적 참조"

    ARTICLES ||..o{ ARTICLE_INTERESTS : "관심사 연결 FK"
    ARTICLES ||..o{ ARTICLE_VIEWS : "조회 기록 FK"
    ARTICLES ||..o{ COMMENTS : "댓글 - 논리적 참조"

    COMMENTS ||..o{ COMMENT_LIKES : "좋아요 FK"

    INTERESTS |o..o{ NOTIFICATIONS : "관심사 알림 - 논리적 참조"
    COMMENTS |o..o{ NOTIFICATIONS : "댓글 알림 - 논리적 참조"

    USERS {
        uuid id PK
        varchar email UK
        varchar password
        varchar nickname
        timestamptz created_at
        timestamptz deleted_at
    }

    INTERESTS {
        uuid id PK
        varchar name UK
        bigint subscriber_count
    }

    INTEREST_KEYWORDS {
        uuid interest_id FK
        varchar keyword
    }

    SUBSCRIPTIONS {
        uuid id PK
        uuid interest_id FK
        uuid user_id
        timestamptz created_at
    }

    ARTICLES {
        uuid id PK
        text source
        text source_url UK
        text title
        timestamptz publish_date
        text summary
        bigint view_count
        bigint comment_count
        boolean deleted
    }

    ARTICLE_INTERESTS {
        uuid article_id FK
        uuid interest_id
    }

    ARTICLE_VIEWS {
        uuid id PK
        uuid article_id FK
        uuid user_id
        timestamptz created_at
    }

    COMMENTS {
        uuid id PK
        uuid article_id
        uuid user_id
        varchar content
        bigint like_count
        boolean deleted
        timestamptz deleted_at
        timestamptz created_at
        timestamptz updated_at
    }

    COMMENT_LIKES {
        uuid id PK
        uuid comment_id FK
        uuid user_id
        timestamptz created_at
    }

    NOTIFICATIONS {
        uuid id PK
        uuid user_id
        varchar content
        varchar resource_type
        uuid resource_id
        boolean confirmed
        timestamptz created_at
        timestamptz updated_at
    }
```

### 2. 테이블별 역할

| 테이블 | 역할 |
| --- | --- |
| users | 사용자 계정 및 회원 정보 관리 |
| interests | 관심사 정보 및 구독자 수 관리 |
| interest_keywords | 관심사별 검색 키워드 관리 |
| subscriptions | 사용자와 관심사의 구독 관계 관리 |
| articles | 외부에서 수집한 뉴스 기사 관리 |
| article_interests | 뉴스 기사와 관심사의 연결 정보 관리 |
| article_views | 사용자별 기사 조회 기록 관리 |
| comments | 기사에 등록된 댓글 관리 |
| comment_likes | 사용자별 댓글 좋아요 관리 |
| notifications | 관심사 및 댓글 관련 알림 관리 |

### 3. 데이터 정합성 및 제약조건

| 테이블 | UNIQUE 제약조건 | 목적 |
| --- | --- | --- |
| users | email | 중복 회원가입 방지 |
| interests | name | 동일한 관심사 이름 등록 방지 |
| subscriptions | interest_id, user_id | 중복 구독 방지 |
| articles | source_url | 동일 기사 중복 저장 방지 |
| article_interests | article_id, interest_id | 기사와 관심사의 중복 연결 방지 |
| article_views | article_id, user_id | 동일 사용자의 중복 조회 기록 방지 |
| comment_likes | comment_id, user_id | 중복 좋아요 방지 |

- PK와 FK를 활용하여 엔티티 식별 및 연관관계를 관리합니다.
- UNIQUE 제약조건을 활용하여 중복 데이터 저장을 방지합니다.
- 다른 도메인 간에는 UUID 기반의 논리적 참조를 사용합니다.
- 사용자, 뉴스 기사, 댓글은 논리 삭제를 지원합니다.
- 알림은 resource_type과 resource_id를 사용하여
  관심사(INTEREST) 또는 댓글(COMMENT)을 참조합니다.
- 논리적 참조에는 물리적인 외래 키 제약조건이 적용되지 않습니다.

### 4. Spring Batch 메타데이터 ERD

뉴스 자동 수집, 기사 백업 및 알림 정리 작업의
실행 이력과 상태를 관리하기 위해 Spring Batch 표준
메타데이터 테이블을 사용합니다.

```mermaid
erDiagram
    BATCH_JOB_INSTANCE ||..o{ BATCH_JOB_EXECUTION : "실행"
    BATCH_JOB_EXECUTION ||..o{ BATCH_JOB_EXECUTION_PARAMS : "실행 매개변수"
    BATCH_JOB_EXECUTION ||..o{ BATCH_STEP_EXECUTION : "세부 작업"
    BATCH_JOB_EXECUTION ||--o| BATCH_JOB_EXECUTION_CONTEXT : "실행 상태"
    BATCH_STEP_EXECUTION ||--o| BATCH_STEP_EXECUTION_CONTEXT : "세부 상태"

    BATCH_JOB_INSTANCE {
        bigint job_instance_id PK
        bigint version
        varchar job_name
        varchar job_key
    }

    BATCH_JOB_EXECUTION {
        bigint job_execution_id PK
        bigint job_instance_id FK
        bigint version
        timestamp create_time
        timestamp start_time
        timestamp end_time
        varchar status
        varchar exit_code
        varchar exit_message
        timestamp last_updated
    }

    BATCH_JOB_EXECUTION_PARAMS {
        bigint job_execution_id FK
        varchar parameter_name
        varchar parameter_type
        varchar parameter_value
        char identifying
    }

    BATCH_JOB_EXECUTION_CONTEXT {
        bigint job_execution_id PK, FK
        varchar short_context
        text serialized_context
    }

    BATCH_STEP_EXECUTION {
        bigint step_execution_id PK
        bigint job_execution_id FK
        bigint version
        varchar step_name
        timestamp create_time
        timestamp start_time
        timestamp end_time
        varchar status
        bigint commit_count
        bigint read_count
        bigint filter_count
        bigint write_count
        bigint read_skip_count
        bigint write_skip_count
        bigint process_skip_count
        bigint rollback_count
        varchar exit_code
        varchar exit_message
        timestamp last_updated
    }

    BATCH_STEP_EXECUTION_CONTEXT {
        bigint step_execution_id PK, FK
        varchar short_context
        text serialized_context
    }
```

| 테이블 | 역할 |
| --- | --- |
| BATCH_JOB_INSTANCE | Job 인스턴스 관리 |
| BATCH_JOB_EXECUTION | Job 실행 이력 및 결과 관리 |
| BATCH_JOB_EXECUTION_PARAMS | Job 실행 매개변수 관리 |
| BATCH_JOB_EXECUTION_CONTEXT | Job 실행 컨텍스트 관리 |
| BATCH_STEP_EXECUTION | Step 실행 이력 및 처리 건수 관리 |
| BATCH_STEP_EXECUTION_CONTEXT | Step 실행 컨텍스트 관리 |

- Spring Batch 표준 메타데이터 테이블 6개 사용
- ID 생성을 위한 Sequence 3개 사용
- Job 이름과 Job Key에 복합 UNIQUE 제약조건 적용
- Job 및 Step 실행 상태, 처리 결과, 실패 원인 관리
- 서비스 테이블과 배치 메타데이터 테이블 분리

초기화 SQL 경로:

`src/main/resources/db/batch/schema-postgresql.sql`

### 5. MongoDB 사용자 활동 내역

사용자 활동 내역 관리를 위해 MongoDB 환경을 구성합니다.

- 사용자 활동 내역 조회
- 관심사 구독 활동 관리
- 기사 조회 활동 관리
- 댓글 작성 및 좋아요 활동 관리

현재 MongoDB 연결 환경이 구성되어 있으며,
실제 Document 및 Collection 구조는 구현 완료 후 반영합니다.

### 6. 뉴스 기사 백업 및 복구

Spring Batch와 Scheduler를 활용하여 PostgreSQL에
저장된 뉴스 기사를 발행일별로 백업합니다.

```mermaid
flowchart LR
    S[Spring Scheduler] --> B[Spring Batch]
    B --> BS[ArticleBackupService]
    PG[(PostgreSQL)] --> BS
    BS --> ST[ArticleBackupStorage]
    ST --> L[Local JSON Storage]

    L --> RS[ArticleRestoreService]
    RS --> PG

    ST -. 추후 연동 .-> S3[(AWS S3)]
```

백업 파일 저장 경로:

`backups/articles/YYYY-MM-DD.json`

- 발행일 기준 기사 데이터 백업
- 기존 백업 데이터 유지 및 중복 방지
- 유실 기사 및 유효한 관심사 연결 정보 복구
- 원본 기사 URL 기반 중복 복구 방지
- 저장소 인터페이스를 통한 AWS S3 확장 지원

백업 데이터는 별도의 PostgreSQL 테이블을 생성하지 않고
현재 로컬 JSON 파일로 관리합니다.
AWS S3 연동은 추후 진행합니다.
## 프로젝트 구조

도메인 단위로 패키지를 구성하고, 각 도메인 내부에서 Controller, Service, Repository, Entity 및 DTO의 책임을 분리합니다.

```text
sb15-monew-team02/
├── frontend/                 # React 프론트엔드
│   ├── public/
│   └── src/
│       ├── api/              # 백엔드 API 연동
│       ├── app/              # 라우팅 및 레이아웃
│       ├── assets/           # 이미지 및 아이콘
│       ├── features/         # 도메인별 화면 및 기능
│       ├── shared/           # 공통 컴포넌트 및 유틸리티
│       ├── styles/
│       └── types/
│
├── src/
│   ├── main/
│   │   ├── java/com/sprint/mission/sb15monewteam02/
│   │   │   │
│   │   │   ├── common/               # 공통 기능
│   │   │   │   ├── config/
│   │   │   │   ├── dto/
│   │   │   │   ├── exception/
│   │   │   │   └── logging/
│   │   │   │
│   │   │   ├── user/                 # 사용자 관리
│   │   │   │   ├── controller/
│   │   │   │   ├── dto/
│   │   │   │   ├── entity/
│   │   │   │   ├── repository/
│   │   │   │   └── service/
│   │   │   │
│   │   │   ├── interest/             # 관심사 및 구독
│   │   │   │   ├── controller/
│   │   │   │   ├── dto/
│   │   │   │   ├── entity/
│   │   │   │   ├── repository/
│   │   │   │   └── service/
│   │   │   │
│   │   │   ├── article/              # 뉴스 기사 관리
│   │   │   │   ├── controller/
│   │   │   │   ├── dto/
│   │   │   │   ├── entity/
│   │   │   │   ├── exception/
│   │   │   │   ├── repository/
│   │   │   │   ├── service/
│   │   │   │   ├── collection/       # 뉴스 수집 및 자동화
│   │   │   │   │   ├── batch/
│   │   │   │   │   ├── client/
│   │   │   │   │   ├── dto/
│   │   │   │   │   ├── filter/
│   │   │   │   │   ├── mapper/
│   │   │   │   │   ├── metrics/
│   │   │   │   │   └── service/
│   │   │   │   └── backup/           # 기사 백업 및 복구
│   │   │   │       ├── batch/
│   │   │   │       ├── dto/
│   │   │   │       ├── service/
│   │   │   │       └── storage/
│   │   │   │
│   │   │   ├── comment/              # 댓글 및 좋아요
│   │   │   │   ├── controller/
│   │   │   │   ├── dto/
│   │   │   │   ├── entity/
│   │   │   │   ├── event/
│   │   │   │   ├── exception/
│   │   │   │   ├── mapper/
│   │   │   │   ├── port/
│   │   │   │   ├── repository/
│   │   │   │   └── service/
│   │   │   │
│   │   │   ├── notification/         # 알림 관리
│   │   │   │   ├── batch/
│   │   │   │   ├── controller/
│   │   │   │   ├── dto/
│   │   │   │   ├── entity/
│   │   │   │   ├── exception/
│   │   │   │   ├── listener/
│   │   │   │   ├── repository/
│   │   │   │   └── service/
│   │   │   │
│   │   │   └── Sb15MonewTeam02Application.java
│   │   │
│   │   └── resources/
│   │       ├── application.yaml
│   │       ├── application-dev.yaml
│   │       ├── application-prod.yaml
│   │       ├── logback-spring.xml
│   │       ├── db/
│   │       │   └── batch/
│   │       │       └── schema-postgresql.sql
│   │       └── static/               # 프론트엔드 정적 리소스
│   │
│   └── test/
│       ├── java/com/sprint/mission/sb15monewteam02/
│       │   ├── article/
│       │   │   ├── backup/
│       │   │   ├── collection/
│       │   │   ├── controller/
│       │   │   ├── entity/
│       │   │   ├── repository/
│       │   │   └── service/
│       │   ├── comment/
│       │   ├── common/
│       │   ├── interest/
│       │   └── notification/
│       └── resources/
│           └── application.properties
│
├── gradle/
├── .env.example
├── .gitignore
├── build.gradle
├── settings.gradle
├── Dockerfile
├── docker-compose.yml
├── gradlew
├── gradlew.bat
└── README.md
```

뉴스 기사 담당 영역을 중심으로 표시한 구조입니다. 사용자, 관심사, 활동 내역, 댓글, 알림 및 백업·복구 도메인의 전체 패키지 구조는 팀 통합에 따라 확정합니다.

## 실행 방법

### 사전 준비

- Java 17
- Docker 및 Docker Compose
- Naver News API 인증정보 (네이버 수집 기능 사용 시)

### 1. 환경변수 설정

프로젝트 루트의 `.env.example`을 참고하여 `.env`를 작성합니다. 다음은 로컬 Spring Boot 실행에 필요한 주요 환경변수입니다.

| 환경변수 | 설명 |
| --- | --- |
| `DB_USER` | Docker PostgreSQL 사용자 |
| `DB_PASSWORD` | Docker PostgreSQL 비밀번호 |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5433/monew_db` |
| `SPRING_DATASOURCE_USERNAME` | Spring Boot DB 사용자 (`DB_USER`와 동일) |
| `SPRING_DATASOURCE_PASSWORD` | Spring Boot DB 비밀번호 (`DB_PASSWORD`와 동일) |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | 로컬 개발 시 `update` 권장 |
| `NAVER_CLIENT_ID` | 네이버 뉴스 API 인증 ID |
| `NAVER_CLIENT_SECRET` | 네이버 뉴스 API 인증 키 |
| `NAVER_NEWS_URL` | 네이버 뉴스 API 요청 주소 |
| `ARTICLE_TEST_DATABASE_PASSWORD` | 별도 기사 테스트 DB 비밀번호 |

인증정보 및 비밀번호는 Git에 커밋하지 않습니다. IntelliJ에서 직접 실행하는 경우 Run/Debug Configuration의 환경변수 또는 EnvFile 설정을 통해 `.env`의 값을 전달합니다. `.env` 파일을 만드는 것만으로 로컬 Spring Boot에 자동 적용되는 것은 아닙니다.

### 2. PostgreSQL 실행

```bash
docker compose up -d db
```

호스트에서 PostgreSQL에 접속하는 포트는 `5433`, 데이터베이스 이름은 `monew_db`입니다.

### 3. Spring Boot 실행

IntelliJ에서 `Sb15MonewTeam02Application`을 실행하거나, 위 환경변수를 실행 환경에 설정한 뒤 Gradle Wrapper를 사용합니다.

```bash
./gradlew bootRun
```

Windows PowerShell에서는 `./gradlew.bat bootRun`을 사용합니다.

> 기존 공통 JPA 설정의 `ddl-auto: create`는 애플리케이션 시작 시 테이블을 재생성할 수 있습니다. 기존 개발 데이터를 유지하려면 실행 환경에서 `SPRING_JPA_HIBERNATE_DDL_AUTO=update`를 설정하고 실제 적용 여부를 확인해야 합니다. 운영 DB에는 검토 없이 `create` 또는 `update`를 사용하지 않습니다.

### 4. 서비스 확인

| 구분 | 주소 |
| --- | --- |
| 서비스 | [localhost:8080](http://localhost:8080) |
| Swagger UI | [API 문서](http://localhost:8080/swagger-ui/index.html) |
| OpenAPI | [JSON 명세](http://localhost:8080/v3/api-docs) |
| Health | [서버 상태](http://localhost:8080/actuator/health) |
| Metrics | [메트릭 목록](http://localhost:8080/actuator/metrics) |

Spring Batch Job의 시작 시 자동 실행과 뉴스 Scheduler는 기본적으로 비활성화되어 있습니다. 실제 외부 뉴스 수집은 제공처의 이용 조건을 확인한 환경에서 활성화합니다.

## 테스트 및 품질 관리

JUnit과 Mockito를 이용해 서비스 비즈니스 로직, 예외 처리 및 외부 뉴스 수집 흐름을 검증합니다. PostgreSQL 관련 테스트는 개발 DB와 분리된 테스트 환경에서 수행합니다.

| 테스트 영역 | 검증 내용 |
| --- | --- |
| Entity / DTO | 데이터 유효성 및 상태 변경 |
| Repository | 기사 저장, 검색, 정렬 및 DB 제약조건 |
| Service | 중복 저장 방지, 관심사 병합, 조회수 관리, 예외 처리 |
| Controller | REST API 요청·응답 및 공통 예외 처리 |
| 외부 뉴스 수집 | 뉴스 변환, 키워드 매칭, 수집·저장 실패 대응 |
| Batch / Scheduler | Tasklet 실행 흐름, Job 실행 요청 및 예외 처리 |
| Monitoring | 실행 결과 기록 및 커스텀 메트릭 |
| Backup Storage | JSON 파일 저장, 조회 및 갱신 |
| Backup Service | 날짜별 백업, 기존 데이터 유지 및 중복 방지 |
| Restore Service | 유실 기사 복구, 중복 복구 방지 및 날짜 검증 |

네이버 API 실제 호출은 선택적으로 실행하는 테스트로 검증하며, 외부 RSS 테스트는 네트워크 및 제공처 상태의 영향을 받습니다. 외부 API를 모킹하는 단위 테스트는 실제 네트워크를 사용하지 않습니다.

**검증 범위:** 기사 관련 주요 테스트 및 네이버 API 응답 변환을 확인했습니다. 실제 Batch의 DB 실행 이력·기사 저장, 자동 초기화, 프론트엔드 통합, 전체 테스트 커버리지는 최종 검증이 필요합니다.

테스트 실행 전에 데이터소스가 개발용 DB나 운영 DB가 아닌 별도 테스트 DB를 가리키는지 반드시 확인합니다. 팀의 테스트 커버리지 목표는 80% 이상이며, 측정 결과는 최종 검증 후 반영합니다.

## 협업 방식

| 브랜치 | 역할 |
| --- | --- |
| `main` | 최종 제출 및 배포 |
| `develop` | 팀 기능 통합 |
| `feature/*` | 개별 기능 개발 |
| `fix/*` | 버그 수정 |

기능 브랜치에서 작업한 뒤 `develop`으로 Pull Request를 작성하고 팀 리뷰를 거쳐 병합합니다. 공통 API 응답, 데이터베이스 스키마 및 도메인 간 연동 변경은 담당자 간 협의를 거칩니다.
