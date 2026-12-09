# 2조 - 모뉴 MONEW

> 팀 협업 문서: https://app.notion.com/p/sb15-monew-team02-41e64a15553180e4989be4d1fadfec80?source=copy_link

## 팀원 구성

| 이름 | GitHub | 담당 영역 |
| --- | --- | --- |
| 이겸희 | [LeeKyumhi](https://github.com/LeeKyumhi) | 사용자 및 사용자 활동 내역 |
| 이대원 | [Oneday04](https://github.com/Oneday04) | 관심사 및 구독 |
| 최주영 | [ohkr1123-commits](https://github.com/ohkr1123-commits) | 뉴스 기사 및 뉴스 수집, 마이페이지 및 개인 기사 보관함 |
| 최태민 | [ctm0522](https://github.com/ctm0522) | 댓글 및 좋아요 |
| 김현수 | [uhae451-wq](https://github.com/uhae451-wq) | 알림 및 기사 백업·복구, 라운지, AWS 배포 |

## 프로젝트 소개

**모뉴는 여러 출처의 뉴스를 수집하여 사용자의 관심사에 맞는 기사를 제공하고, 댓글과 좋아요를 통해 의견을 나누며 개인의 지식을 축적할 수 있는 맞춤형 뉴스 서비스입니다.**

Naver News API와 한국경제·조선일보·연합뉴스 RSS를 통합하는 뉴스 수집 파이프라인을 제공합니다. 사용자는 관심 있는 기사를 개인 보관함에 저장하고, 폴더와 메모를 활용하여 정보를 체계적으로 관리할 수 있습니다.

PostgreSQL과 MongoDB를 함께 활용하며, AWS S3 기반 기사 백업 및 날짜별 유실 데이터 복구를 통해 데이터 안정성을 확보합니다.

- 프로젝트 주제: MongoDB 및 PostgreSQL 백업 및 복구 시스템
- 프로젝트 기간: 2026.11.20 ~ 2026.12.10
- 개발 인원: 백엔드 개발자 5명
- 진행 상태: 주요 기능 구현 및 서비스 배포

### 주요 기능 및 개발 목표

| 영역 | 개발 내용 |
| --- | --- |
| 사용자 관리 | 회원가입, 로그인, 사용자 정보 수정, 논리·물리 삭제 |
| 관심사 관리 | 관심사 및 키워드 관리, 관심사 구독·구독 취소 |
| 뉴스 기사 관리 | 기사 검색·필터·정렬, 상세 조회, 기사 뷰 등록, 논리·물리 삭제 |
| 뉴스 수집 | Naver API 및 RSS 연동, 주기적 수집, 중복 수집 방지 |
| 댓글 관리 | 댓글 등록·수정·삭제, 좋아요 및 좋아요 취소 |
| 활동 내역 관리 | MongoDB를 활용한 사용자 활동 내역 저장 및 조회 최적화 |
| 알림 관리 | 댓글 좋아요·답글·관심사 신규 기사 알림, 읽음/안읽음 표시, 알림 클릭 시 대상 화면 이동, 7일 지난 알림 정리 배치 |
| 라운지 | 키워드별 커뮤니티, 기사 인용 글·댓글·좋아요, 투표, 핫한 라운지·인기 글 |
| 백업 및 복구 | S3 기사 백업, 날짜별 백업과 현재 DB 비교, 유실 기사 복구 |
| 마이페이지 | 저장한 기사, 내가 만든 관심사, 메모 모아보기 |
| 개인 기사 보관함 | 기사 저장·취소, 사용자별 저장 기사 조회, 중복 저장 방지 |
| 폴더 관리 | 폴더 생성·수정·삭제, 드래그 앤 드롭을 활용한 기사 분류 |
| 개인 메모 관리 | 메모 작성·수정·삭제, 검색 및 정렬, 작성일·수정일 관리 |
| 생성 관심사 관리 | 본인이 생성한 관심사 조회, 키워드 수정 및 관심사 삭제 |


## 기술 스택

아래는 프로젝트에서 사용할 기술입니다. 배치, API 문서화 및 배포 환경은 개발 과정에서 구성할 예정입니다.

| 구분 | 기술 |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot |
| Database & ORM | PostgreSQL, Spring Data JPA, MongoDB, Spring Data MongoDB |
| Batch & Scheduling | Spring Batch, Spring Scheduler |
| Documentation | springdoc-openapi, Swagger UI |
| Test | JUnit, Mockito, JaCoCo |
| Storage | AWS S3 |
| Infra & CI/CD | AWS ECS Fargate, ECR, Secrets Manager, CloudWatch Logs, Tailscale, GitHub Actions(OIDC), DuckDNS |
| External API | Naver News API, 한국경제·조선일보·연합뉴스 RSS |
| 제공 프론트엔드 | React, TypeScript, Vite |
| 협업 도구 | Git, GitHub, Notion |

## 협업 규칙

다음은 협업 규칙 초안이며, 팀 합의 후 확정합니다.

### Git 브랜치 전략

| 브랜치 | 용도 |
| --- | --- |
| `main` | 최종 제출 및 배포용 브랜치 |
| `develop` | 개발 내용을 통합하고 테스트하는 브랜치 |
| `feature/기능명` | 개별 기능 개발용 브랜치 |
| `fix/버그명` | 개발 중 발견한 버그 수정용 브랜치 |

- `feature/*`, `fix/*` 브랜치는 `develop`에서 생성하고, `develop`으로 PR을 올립니다.
- `main`에는 `develop`을 병합하는 릴리스 PR만 올립니다.

### 리뷰 규칙

- PR은 팀원 2명 이상의 코드 리뷰와 Approve를 받은 뒤 Merge합니다.
- PR에는 변경 목적, 주요 구현 내용, 테스트 결과를 작성합니다.
- 공통 응답 형식, DB 스키마, 도메인 간 연동 방식의 변경은 관련 담당자와 먼저 협의합니다.

### 개발 및 테스트 규칙

- 각 담당자는 기능 구현부터 유효성 검사, 예외 처리, 로그, 테스트, API 문서화, 프론트엔드 연동까지 책임집니다.
- TDD 사이클을 적용하고 테스트 커버리지 80% 이상을 목표로 합니다. 측정 범위와 기준은 팀에서 합의합니다.
- CI/CD 초기 구성과 배포 검증은 공동으로 진행합니다.
- API 경로, 요청·응답 형식, 커서 페이지네이션은 제공된 API 명세를 기준으로 구현합니다.

## 팀원별 구현 기능 상세

아래는 총 29개 API에 대한 담당 계획입니다. 팀원 확정 후 이름과 GitHub 계정을 기입하고, 구현 결과 화면이나 GIF를 추가합니다.

### 1번 사용자 및 사용자 활동 내역

담당자: 이겸희 / [LeeKyumhi](https://github.com/LeeKyumhi)

| Method | 경로 | 기능 |
| --- | --- | --- |
| POST | `/api/users` | 회원가입 |
| POST | `/api/users/login` | 로그인 |
| PATCH | `/api/users/{userId}` | 사용자 정보 수정 |
| DELETE | `/api/users/{userId}` | 사용자 논리 삭제 |
| DELETE | `/api/users/{userId}/hard` | 사용자 물리 삭제 |
| GET | `/api/user-activities/{userId}` | 사용자 활동 내역 조회 |

- MongoDB 활동 내역 모델링 및 저장·조회
- 각 도메인에서 발생하는 활동 정보 반영

### 2번 관심사 및 구독

담당자: 이대원 / [Oneday04](https://github.com/Oneday04)

| Method | 경로 | 기능 |
| --- | --- | --- |
| GET | `/api/interests` | 관심사 목록 조회 |
| POST | `/api/interests` | 관심사 등록 |
| PATCH | `/api/interests/{interestId}` | 관심사 정보 수정 |
| DELETE | `/api/interests/{interestId}` | 관심사 물리 삭제 |
| POST | `/api/interests/{interestId}/subscriptions` | 관심사 구독 |
| DELETE | `/api/interests/{interestId}/subscriptions` | 관심사 구독 취소 |

- 관심사·키워드·구독 관계 설계
- 관심사 검색·정렬 및 커서 페이지네이션

### 3번 뉴스 기사 및 뉴스 수집

담당자: 최주영 / [ohkr1123-commits](https://github.com/ohkr1123-commits)

| Method | 경로 | 기능 |
| --- | --- | --- |
| GET | `/api/articles` | 뉴스 기사 목록 조회 |
| GET | `/api/articles/{articleId}` | 뉴스 기사 단건 조회 |
| GET | `/api/articles/sources` | 출처 목록 조회 |
| POST | `/api/articles/{articleId}/article-views` | 기사 뷰 등록 |
| DELETE | `/api/articles/{articleId}` | 뉴스 기사 논리 삭제 |
| DELETE | `/api/articles/{articleId}/hard` | 뉴스 기사 물리 삭제 |

- Naver API 및 한국경제·조선일보·연합뉴스 RSS 연동
- 기사 수집 배치, 중복 수집 방지 및 외부 연동 실패 처리
- 기사 검색·필터·정렬 및 커서 페이지네이션

### 4번 댓글 및 좋아요

담당자: 최태민 / [ctm0522](https://github.com/ctm0522)

| Method | 경로 | 기능 |
| --- | --- | --- |
| GET | `/api/comments` | 댓글 목록 조회 |
| POST | `/api/comments` | 댓글 등록 |
| PATCH | `/api/comments/{commentId}` | 댓글 정보 수정 |
| DELETE | `/api/comments/{commentId}` | 댓글 논리 삭제 |
| DELETE | `/api/comments/{commentId}/hard` | 댓글 물리 삭제 |
| POST | `/api/comments/{commentId}/comment-likes` | 댓글 좋아요 |
| DELETE | `/api/comments/{commentId}/comment-likes` | 댓글 좋아요 취소 |

- 좋아요 중복 방지 및 동시성 처리
- 댓글 정렬 및 커서 페이지네이션

### 5번 알림 및 기사 백업과 복구

담당자: 김현수 / [uhae451-wq](https://github.com/uhae451-wq)

| Method | 경로 | 기능 |
| --- | --- | --- |
| GET | `/api/notifications` | 알림 목록 조회 |
| PATCH | `/api/notifications` | 전체 알림 확인 |
| PATCH | `/api/notifications/{notificationId}` | 알림 확인 |
| GET | `/api/articles/restore` | 뉴스 복구 |

- 상세 요구사항에 따른 알림 생성 및 커서 페이지네이션
- 오래된 알림 정리 배치
- S3 기사 백업 및 날짜별 유실 데이터 비교·복구
- 백업·복구 작업의 실패 및 재실행 처리
- 댓글 좋아요·답글 알림, 구독 관심사의 신규 기사 알림(AOP)
- 알림 읽음/안읽음 표시 및 알림 클릭 시 해당 기사·댓글·라운지 글로 이동
- Spring Batch Tasklet 기반 7일 지난 알림 정리 배치 (매일 03:00)
- Swagger(springdoc-openapi) 초기 설정

### 7번 라운지

담당자: 김현수 / [uhae451-wq](https://github.com/uhae451-wq)

| Method | 경로 | 기능 |
| --- | --- | --- |
| GET | `/api/lounges/home` | 라운지 홈 (내 라운지·핫한 라운지) |
| GET | `/api/lounges` | 라운지 목록·검색 |
| GET | `/api/lounges/{loungeId}` | 라운지 상세 |
| GET | `/api/lounges/{loungeId}/posts` | 라운지 최신 글 |
| GET | `/api/lounges/{loungeId}/hot-posts` | 라운지 핫한 글 |
| GET | `/api/lounges/{loungeId}/polls` | 라운지 투표 글 |
| GET | `/api/lounges/{loungeId}/articles` | 글쓰기용 최근 기사 |
| GET | `/api/lounges/by-article/{articleId}` | 기사의 라운지 조회 |
| POST | `/api/lounge-posts` | 라운지 글 작성 (투표 포함) |
| GET | `/api/lounge-posts/popular` | 기간별 인기 글 |
| GET / PATCH / DELETE | `/api/lounge-posts/{postId}` | 글 조회·수정·삭제 |
| POST / DELETE | `/api/lounge-posts/{postId}/likes` | 글 좋아요·취소 |
| GET / POST | `/api/lounge-posts/{postId}/comments` | 글 댓글 조회·작성 |
| PATCH / DELETE | `/api/lounge-posts/comments/{commentId}` | 글 댓글 수정·삭제 |
| POST | `/api/lounge-posts/{postId}/poll/votes` | 투표 |

- 관심사 키워드마다 라운지를 열고, 기사 1개를 인용해 최대 3개 라운지에 글 작성
- 관심사 등록·추천 카드 관심사 생성 시 AOP로 라운지 자동 생성 (관심사 코드 수정 없음)
- 투표(선택지 2~5개, 1인 1표, 하루·3일·일주일 마감), 의견 갈림 표시
- 라운지 글 좋아요·댓글 알림, 글 상세에서 라운지로 돌아가기

### AWS 배포

담당자: 김현수 / [uhae451-wq](https://github.com/uhae451-wq)

- ECS Fargate 태스크 1개에 앱 + Tailscale + gost(db-proxy) 사이드카 구성, RDS 없이 팀원 PC의 PostgreSQL·MongoDB에 Tailscale로 연결
- ECR 이미지, Secrets Manager 비밀값, CloudWatch Logs 로그
- `main` 푸시 시 GitHub Actions(OIDC)로 빌드·배포, 배포 후 바뀐 공인 IP로 DuckDNS 주소 자동 갱신


### 6번 마이페이지 및 개인 기사 보관함

담당자: 최주영 / [ohkr1123-commits](https://github.com/ohkr1123-commits)

| Method | 경로 | 기능 |
| --- | --- | --- |
| GET | `/api/bookmarks` | 개인 저장 기사 및 폴더 조회 |
| PUT | `/api/bookmarks/articles/{articleId}` | 기사 저장 |
| DELETE | `/api/bookmarks/articles/{articleId}` | 기사 저장 취소 |
| POST | `/api/bookmarks/folders` | 개인 폴더 생성 |
| PATCH | `/api/bookmarks/folders/{folderId}` | 폴더 이름 수정 |
| DELETE | `/api/bookmarks/folders/{folderId}` | 폴더 삭제 |
| PATCH | `/api/bookmarks/articles/{articleId}/folder` | 기사 폴더 이동 및 분류 해제 |
| PUT | `/api/bookmarks/articles/{articleId}/memo` | 개인 메모 작성 및 수정 |
| DELETE | `/api/bookmarks/articles/{articleId}/memo` | 개인 메모 삭제 |
| GET | `/api/interests/me` | 본인이 생성한 관심사 조회 |

- JWT 인증 기반 사용자별 데이터 접근 권한 검증
- 사용자별 기사 및 폴더 중복 생성 방지
- DB UNIQUE 제약조건 및 트랜잭션을 활용한 동시성 처리
- 드래그 앤 드롭 기반 기사 폴더 분류
- 기사별 개인 메모 및 작성·수정 시각 관리
- 관심사 구독 취소와 관계없이 저장 기사 유지
- 기사 및 사용자 삭제 시 연관 데이터 처리
- Spring Data JPA EntityGraph를 활용한 N+1 조회 문제 방지
- 프론트엔드와 REST API 연동

## ER 다이어그램

1. 핵심 뉴스 · 사용자 · 관심사 · 댓글 · 알림 · 북마크
   <img width="8191" height="3232" alt="1-1" src="https://github.com/user-attachments/assets/c9b62215-94cf-47eb-8166-7463fe05c256" />
2. 라운지 · 투표 도메인
   <img width="8192" height="6867" alt="2-1" src="https://github.com/user-attachments/assets/73ed7894-efb5-4009-a5b6-1097ecdbc598" />
3. MongoDB 활동 내역 & Spring Batch 메타데이터
   <img width="8192" height="6787" alt="3-1" src="https://github.com/user-attachments/assets/815368f5-2e37-40e6-8726-7b41294be2a6" />

## 파일 구조

아래는 도메인별 개발을 위한 목표 구조입니다. 초기 생성 파일 외의 패키지는 해당 기능을 구현하면서 추가합니다.

```text
sb15-monew-team02/
├── src/main/
│   ├── java/com/sprint/mission/sb15monewteam02/
│   │   ├── Sb15MonewTeam02Application.java
│   │   ├── common/          # 공통 설정·응답·예외 처리
│   │   ├── user/            # [1번] 사용자
│   │   ├── useractivity/    # [1번] MongoDB 사용자 활동 내역
│   │   ├── interest/        # [2번] 관심사·키워드·구독
│   │   ├── article/         # [3번] 기사·기사 뷰
│   │   ├── collection/      # [3번] 외부 뉴스 연동·수집 배치
│   │   ├── comment/         # [4번] 댓글·좋아요
│   │   ├── notification/    # [5번] 알림·정리 배치
│   │   └── backup/          # [5번] 기사 백업·복구
│   │   ├── lounge/          # [7번] 라운지·글·댓글·투표
│   │   ├── bookmark/        # [6번] 마이페이지·기사 보관함·폴더·메모
│   └── resources/
│       ├── application.yaml
│       ├── application-dev.yaml
│       ├── application-prod.yaml
│       └── static/          # 제공된 프론트엔드 정적 리소스
├── src/test/java/           # 담당 기능별 테스트
├── frontend/               # 제공된 프론트엔드 소스
├── build.gradle
└── README.md
```

## 파일 상세 구조

기능 변경 시 관련 코드를 함께 찾고 담당 범위를 구분할 수 있도록 도메인형 패키지를 사용합니다.

### 공통 코드

```text
common/
├── config/                 # API 문서화 등 공통 Spring 설정
├── dto/                    # 공통 커서 페이지 응답
├── exception/              # 에러 코드·커스텀 예외·전역 예외 처리
└── pagination/             # 커서 처리 공통 로직
```

### PostgreSQL 기반 기능

`user`, `interest`, `article`, `comment`, `notification`은 다음 구성을 기본으로 합니다. 구독·기사 뷰·좋아요는 각각 관련 도메인 안에서 관리하는 것을 초기안으로 합니다.

```text
도메인/
├── controller/             # 요청 수신·응답 반환
├── service/                # 비즈니스 규칙·트랜잭션 처리
├── repository/             # DB 저장·검색·조회
├── entity/                 # JPA 엔티티
├── dto/                    # API 요청·응답
└── mapper/                 # 엔티티와 DTO 변환
```

### MongoDB 사용자 활동 내역

```text
useractivity/
├── controller/             # 사용자 활동 내역 조회 API
├── service/                # 활동 내역 반영 및 조회
├── repository/             # MongoDB 저장·조회
├── document/               # 활동 내역 조회용 문서 모델
├── dto/                    # 활동 내역 응답
└── mapper/                 # 문서와 응답 DTO 변환
```

### 외부 뉴스 수집

```text
collection/
├── client/                 # Naver API·출처별 RSS 요청
├── dto/                    # 외부 응답 및 수집 데이터
├── service/                # 데이터 정규화·기사 저장 연동
├── batch/                  # 수집 Job·Step 구성
└── scheduler/              # 수집 작업 실행 시점 관리
```

### 기사 백업 및 복구

```text
backup/
├── controller/             # GET /api/articles/restore
├── service/                # 백업 생성·유실 비교·복구
├── storage/                # S3 백업 파일 저장·조회
├── dto/                    # 백업 데이터 및 복구 결과
├── batch/                  # 백업 Job·Step 구성
└── scheduler/              # 백업 작업 실행 시점 관리
```

### 마이페이지 및 개인 기사 보관함

```text
bookmark/
├── controller/                        # 개인 보관함 REST API
│   └── BookmarkController.java
├── dto/                               # 요청 및 응답 데이터
│   ├── BookmarkFolderRequest.java
│   ├── BookmarkFolderResponse.java
│   ├── BookmarkResponse.java
│   ├── MoveSavedArticleRequest.java
│   ├── SaveArticleMemoRequest.java
│   └── SavedArticleResponse.java
├── entity/                            # PostgreSQL 엔티티
│   ├── BookmarkFolder.java
│   └── SavedArticle.java
├── listener/                          # 사용자 삭제 이벤트 처리
│   └── BookmarkUserEventListener.java
├── repository/                        # 개인 보관함 DB 접근
│   ├── BookmarkFolderRepository.java
│   └── SavedArticleRepository.java
└── service/                           # 비즈니스 로직 및 트랜잭션
    └── BookmarkService.java
```

프론트엔드 마이페이지 관련 구조

```text
frontend/src/
├── api/
│   └── bookmarks/                    # 개인 보관함 API 연동
├── features/
│   └── mypage/
│       ├── components/
│       │   ├── BookmarkFolderPanel.tsx
│       │   ├── SavedArticleList.tsx
│       │   ├── ArticleMemoList.tsx
│       │   ├── MyInterestList.tsx
│       │   └── MyPageTabs.tsx
│       └── hooks/
│           └── useSavedArticles.ts
└── app/routes/private/
    └── MyPage.tsx
```

알림 정리 작업은 `notification` 내부의 `batch`, `scheduler`에서 관리합니다. 기사 복구 API는 `backup`에서 담당하고, 기사 저장 및 조회는 `article` 담당자와 합의한 인터페이스를 통해 연동합니다.

## 구현 홈페이지

- 서비스: http://monew-lounge.duckdns.org:8080/
- API 문서: [Swagger UI (배포)](http://monew-lounge.duckdns.org:8080/swagger-ui/index.html) / [로컬](http://localhost:8080/swagger-ui/index.html)
- OpenAPI 명세: [JSON 명세 (배포)](http://monew-lounge.duckdns.org:8080/v3/api-docs) / [로컬](http://localhost:8080/v3/api-docs)
- 구현된 컨트롤러를 기준으로 API 문서가 자동 생성됩니다. DB 등 서버 실행에 필요한 설정을 먼저 완료해야 합니다.
- 주요 화면:
    - <img width="1435" height="745" alt="기사 페이지" src="https://github.com/user-attachments/assets/21be741a-3dc9-45ba-90fa-5a812544966a" />
   <img width="1920" height="928" alt="스크린샷 2026-12-09 18 17 50" src="https://github.com/user-attachments/assets/bd444064-2244-4c48-bed9-b5f2fd96254e" />
   <img width="1920" height="928" alt="스크린샷 2026-12-09 18 17 55" src="https://github.com/user-attachments/assets/11db3017-ec2f-4583-9454-c5a23c19a200" />
   <img width="1920" height="928" alt="스크린샷 2026-12-09 18 17 59" src="https://github.com/user-attachments/assets/b08089f6-101c-4a3e-8323-72da7885434a" />
   <img width="1920" height="928" alt="스크린샷 2026-12-09 18 18 02" src="https://github.com/user-attachments/assets/c36ee3f1-44d6-4de6-a365-8d66b33d4135" />


## 프로젝트 회고록

- 발표자료: (TODO: 링크 또는 첨부파일)
- 팀/개인 회고: https://app.notion.com/p/sb15-monew-team02-41e64a15553180e4989be4d1fadfec80?source=copy_link
 
 