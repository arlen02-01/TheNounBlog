# The Noun Blog · Backend

티스토리 같은 개인 블로그에서 글 목록의 위치를 옮기거나 이미지와 버튼을 원하는 자리에 배치할 때, 스킨 코드를 직접 다뤄야 하는 불편함에서 출발했습니다. **글을 쓰는 사람이 블록을 조합해 페이지와 모달을 직접 디자인하고, 원하는 시점에 공개할 수 있도록** 만들었습니다.

편집자가 홈 화면을 여러 번 저장해도 방문자는 마지막 발행본을 봅니다. 이 저장소에는 편집과 발행을 처리하는 API, DB 마이그레이션, 성능 측정 도구가 있습니다. 화면 편집기는 별도 프로젝트입니다.

Java 17 · Spring Boot 4.1 · PostgreSQL 17 · Flyway · Docker Compose

개인 프로젝트 · 2026.11.23 시작 · 이 저장소는 백엔드 전용입니다.

[성능 비교](#성능-비교) · [설계](#설계) · [실행](#실행) · [API](#api) · [검증](#검증) · [이슈 기록](#이슈-기록)

## 성능 비교

기능별로 변경 전후를 비교한 **로컬 실측 평균**입니다. 각 항목에서 문제를 발견한 과정, 가설, 시도와 검증 근거를 확인할 수 있습니다.

| HTTP 요청 | 실험 조건 | 기존 | 개선 | 시간 감소 |
| --- | --- | ---: | ---: | ---: |
| [디자인 초안 저장](docs/changes/04-design-jsonb.md) | 300블록 신규 저장, V5 → V6 | 395.16 ms | 24.33 ms | **93.8%** |
| [관리 게시글 목록](docs/changes/06-post-list.md) | 글당 초안 100 KiB, 20건 | 72.41 ms | 11.56 ms | **84.0%** |
| [공개 게시글 상세](docs/changes/07-public-post.md) | 초안 100 KiB, 발행 본문 약 1 KiB | 27.44 ms | 15.36 ms | **44.0%** |
| [통합 검색](docs/changes/03-search-window.md) | 전체 범위, 첫 페이지 20건 | 94.34 ms | 53.55 ms | **43.2%** |
| [공개 디자인](docs/changes/08-public-design.md) | 300블록 페이지, 서명 도입 전 | 12.55 ms | 8.07 ms | **35.7%** |

| 측정 구간 | 실험 조건 | 기존 | 개선 | 시간 감소 |
| --- | --- | ---: | ---: | ---: |
| [브라우저에서 이미지 전체 표시](docs/changes/11-signed-media.md) | 94 KiB PNG 20개, 캐시 끔 | 115.79 ms | 94.57 ms | **18.3%** |
| [블로그 추천 SQL](docs/changes/09-blog-ranking.md) | 전체 기간, 일별 480,429행 | 168.69 ms | 19.97 ms | **88.2%** |
| [카테고리 참조 검사 SQL](docs/changes/10-category-scope.md) | 게시글 32,850개, 참조 없음 | 2.212 ms | 0.063 ms | **97.2%** |

SQL 시간은 해당 쿼리만, HTTP 시간은 요청과 응답을, 브라우저 시간은 화면 표시까지 포함합니다. 각 행은 기능을 변경한 시점의 실험입니다. 초안 저장 수치는 V6 도입 효과이며 V9에서 다시 측정한 값은 아닙니다.

**개별 API가 느려져도 페이지는 빨라질 수 있습니다.** 이미지 20개의 URL을 한 번에 발급하면서 페이지 API 평균은 9.77 ms에서 12.11 ms로 늘었습니다. 대신 이미지마다 반복하던 SQL 4건이 사라져 페이지 전체에서 이미지 요청이 실행한 SQL은 80건에서 0건으로 줄었습니다. 브라우저 전체 표시 시간의 p95도 127.70 ms에서 99.80 ms로 줄었습니다.

## 설계

Java 17 · Spring Boot 4.1.0 · Spring Security · Spring Data JPA · PostgreSQL 17 · Flyway

| 모듈 | 책임 |
| --- | --- |
| [apps/api-user](apps/api-user) | REST API, 세션 인증, 입력 검증, 유스케이스와 트랜잭션, 집계 스케줄러 |
| [modules/persistence](modules/persistence) | 엔티티, 리포지토리, 읽기 전용 Projection, Flyway SQL |
| [modules/web-error](modules/web-error) | HTTP 오류 응답과 도메인별 오류 코드 |
| [modules/common](modules/common) · [modules/domain](modules/domain) | Gradle에서 분리한 공통·도메인 모듈. 현재 주요 유스케이스는 api-user에 위치 |

### 편집과 발행

```mermaid
flowchart LR
  A[편집 요청] --> B[소유권과 버전 확인]
  B --> C[블록 정의와 트리 검증]
  C --> D[(문서별 JSONB 초안)]
  D -->|디자인 발행| E[페이지와 모달 스냅샷]
  E --> F[현재 발행본 포인터]
  F --> G[공개 페이지와 모달]
  G --> H[참조 이미지 URL 일괄 발급]
```

- **검증 단위와 저장 단위**를 구분했습니다. 블록 정의는 허용 속성, 버전과 자식 허용 여부를 관리합니다. 초안 저장 시 문서 안에서 부모 키와 순환을 검사하고, 연결된 미디어와 문서가 해당 블로그에 속하는지 검증합니다. 저장은 블록마다 행을 갱신하지 않고 문서 단위로 수행합니다.
- **디자인 발행**은 블로그 단위입니다. 페이지와 모달을 한 릴리스에 저장하고 공개 포인터를 같은 트랜잭션에서 교체합니다. 게시글은 별도 리비전으로 발행합니다. 소유자에게는 초안을, 방문자에게는 공개 리비전의 제목과 본문을 제공합니다.
- **동시 편집과 생성**에서는 작업본 버전을 대조합니다. 계정당 기본 블로그 한도 3개를 검사할 때는 사용자 행에 비관적 쓰기 잠금을 걸고 개수 확인과 생성을 한 트랜잭션에서 처리합니다.
- **공개 이미지**는 문서의 이미지 ID를 모아 같은 블로그의 미삭제 파일만 일괄 조회합니다. 응답의 `mediaUrls`를 사용하면 이미지 요청마다 공개 문서 JSON을 다시 읽지 않습니다. 로컬 구현은 서명과 만료를 확인하고 파일을 읽습니다. 기존 이미지 경로도 호환을 위해 유지합니다.

> 이미 발급한 URL은 블로그 삭제, 비공개 전환, 재발행 후에도 발급 시점부터 최대 5분간 사용할 수 있습니다. 파일이 실제로 사라지면 읽을 수 없습니다. [서명 키와 접근 정책](docs/security.md)

### 추천과 통계

추천은 공개 조건을 충족하는 블로그·게시글을 조회수 내림차순, 동점이면 ID 오름차순으로 최대 5건 반환합니다. 두 집계 작업은 서로 다른 상태 행을 잠급니다.

| 기간 | 조회 방식 |
| --- | --- |
| `TODAY` | 서울 기준 오늘의 일별 통계 |
| `LAST_7_DAYS` | 어제까지의 6일 요약 + 오늘 |
| `LAST_30_DAYS` | 어제까지의 29일 요약 + 오늘 |
| `ALL_TIME` | 어제까지의 누적값 + 오늘 |

요약과 오늘 중 한쪽에만 기록이 있어도 포함하도록 FULL OUTER JOIN합니다. 어제까지 집계가 끝나지 않았으면 일별 원본으로 계산합니다. 서버 시작과 매일 00:05에 집계를 시도하고 실패 시 00:10, 00:15에 재시도합니다. 차감할 날짜의 반영 이력이 어긋나면 해당 ID를 다시 계산합니다. 매월 1일 01:00에 전체 정합성 검사를 예약합니다. 모두 서울 시간 기준입니다.

소유자 통계는 사용자가 시작일과 종료일을 임의로 지정할 수 있습니다. 기간이 고정된 추천 요약을 강제로 적용하지 않고 블로그와 날짜 범위로 원본을 조회합니다. 게시글이 많고 기간이 길면 이 경로도 느려질 수 있습니다.

## 실행

> 기존 DB를 연결하면 시작 시 Flyway가 실행됩니다. V8에서 기존 블록 테이블을 삭제하므로 [이관 주의사항](#데이터베이스-이관)을 먼저 확인하세요.

Git과 Docker Compose가 필요합니다. 새 환경에서는 저장소 루트에서 다음 명령을 실행하세요. 예시는 Windows PowerShell 기준입니다.

```powershell
git clone https://github.com/arlen02-01/TheNounBlog.git
Set-Location TheNounBlog
docker compose up --build -d
docker compose ps
docker compose logs --tail 80 api-user
```

API 기동 로그를 확인한 뒤 다음 요청으로 연결을 점검합니다.

```powershell
$base = 'http://127.0.0.1:8080'
Invoke-RestMethod "$base/public/posts/popular?period=ALL_TIME"
Invoke-RestMethod "$base/public/blogs/popular?period=LAST_7_DAYS"
Invoke-RestMethod "$base/search?q=Spring&type=ALL&page=0&size=20"
```

발행된 글이 없는 새 DB에서 첫 요청의 정상 응답은 `{"posts":[]}`입니다. 브라우저에서 루트 주소로 접속해도 편집기 화면이 나오지 않습니다. 종료할 때 `docker compose down`을 사용하면 PostgreSQL과 이미지 볼륨은 유지됩니다.

### 설정

기본 포트는 API 8080, PostgreSQL 5432입니다. 설정을 변경하려면 저장소 루트의 로컬 `.env`에 필요한 항목만 작성하세요. 기존 파일은 덮어쓰지 마세요.

| 변수 | 용도 |
| --- | --- |
| `APP_PORT`, `POSTGRES_PORT` | 로컬에서 접근할 포트 |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Compose DB 초기화 및 API 연결 |
| `BLOG_PUBLIC_DOMAIN` | 공개 검색 결과의 블로그 주소에 사용할 도메인 |
| `MEDIA_SIGNING_KEY` | 최소 32바이트 무작위 키를 표준 Base64로 인코딩한 값. 여러 인스턴스가 같은 키를 사용해야 함 |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | JVM을 직접 실행할 때의 DB 연결 설정. [application.yml](apps/api-user/src/main/resources/application.yml) 참고 |

로컬에서 서명 키를 생략하면 서버 시작 시 임시 키를 생성합니다. 재시작하면 기존 서명이 무효화됩니다. 개발용 DB 기본값은 배포 환경에 사용하지 마세요. 키와 세션 쿠키, 서명 URL은 로그나 Git에 남기지 않습니다.

### JVM에서 직접 실행

JDK 17과 저장소의 Gradle Wrapper를 사용합니다. 아직 Compose로 API를 실행 중이면 먼저 해당 서비스를 중지해 포트 충돌을 피하세요. DB 접속 설정을 바꿨다면 JVM 환경 변수도 맞춰야 합니다.

```powershell
docker compose up -d --wait postgres
.\gradlew.bat :apps:api-user:bootRun
```

macOS·Linux에서는 `./gradlew :apps:api-user:bootRun`을 사용합니다. 실행 가능한 JAR은 `:apps:api-user:bootJar`로 빌드합니다.

## API

변경 요청은 세션 쿠키와 CSRF 헤더를 사용합니다. `GET /auth`에서 받은 `headerName`과 `token`으로 요청 헤더를 구성하고 같은 세션을 유지하세요. 로그인하면 세션 ID가 바뀔 수 있으므로 반환된 쿠키를 반영하고 CSRF 값을 다시 받습니다. 오류 응답은 `application/problem+json` 형식이며 클라이언트는 `code`로 분기합니다.

| 기능 | 대표 요청 | 접근 범위 |
| --- | --- | --- |
| 가입·로그인 | `POST /auth/signup`, `POST /auth/login` | 비로그인, CSRF 필요 |
| 내 계정·블로그 | `GET /auth/me`, `GET /blogs`, `POST /blogs/create` | 로그인 |
| 블록 정의 | `GET /block-definitions` | 로그인 |
| 디자인 편집 | `GET·PUT /blogs/{id}/documents/{documentId}/draft` | 소유자 |
| 디자인 발행 | `POST /blogs/{id}/design/publish` | 소유자 |
| 글 관리 | `GET·POST /blogs/{id}/posts`, `POST /blogs/{id}/posts/{postId}/publish` | 소유자 |
| 이미지·분류 | `POST /blogs/{id}/media`, `GET /blogs/{id}/categories` | 소유자 |
| 기간 통계 | `GET /blogs/{id}/stats/overview`, `GET /blogs/{id}/stats/posts` | 소유자, from·to |
| 공개 디자인 | `GET /public/blogs/{subdomain}/pages/{slug}`, `GET /public/blogs/{subdomain}/modals/{documentId}` | 공개 발행본 |
| 공개 게시글 | `GET /public/blogs/{subdomain}/posts/{slug}` | 공개 발행본 |
| 검색·추천 | `GET /search`, `GET /public/blogs/popular`, `GET /public/posts/popular` | 공개 |

검색은 0부터 시작하는 페이지 번호를 사용하며 기본 20건, 최대 100건입니다. 전체 건수를 계산하지 않고 표시할 페이지 범위의 끝을 판단할 만큼만 추가 조회합니다. 결과가 없으면 `startPage=0`, `endPage=-1`, `hasNext=false`입니다. [세부 계약과 오류 코드](docs/api-convention.md)

### 로그인 후 내 계정 확인

로컬에 가입한 계정이 있다면 아래 예시로 세션과 CSRF 처리 과정을 확인할 수 있습니다. 입력 창의 사용자 이름에 이메일을 입력하세요.

```powershell
$base = 'http://127.0.0.1:8080'
$account = Get-Credential -Message 'Local blog account'
$csrf = Invoke-RestMethod "$base/auth" -SessionVariable session
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
$login = @{
    email = $account.UserName
    password = $account.GetNetworkCredential().Password
} | ConvertTo-Json
try {
    Invoke-RestMethod "$base/auth/login" -Method Post -WebSession $session -Headers $headers -ContentType 'application/json' -Body ([Text.Encoding]::UTF8.GetBytes($login)) | Out-Null
} finally {
    Remove-Variable login, account
}
$csrf = Invoke-RestMethod "$base/auth" -WebSession $session
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
Invoke-RestMethod "$base/auth/me" -WebSession $session
```

### 디자인 편집부터 공개까지

1. `GET /blogs`에서 소유한 블로그를 확인합니다. 처음이라면 `POST /blogs/create` 응답에서 블로그 ID와 `homeDocumentId`를 받습니다.
2. 홈 문서 초안을 조회하고 `draftVersion`을 저장 요청의 `baseVersion`으로 보냅니다. 다른 탭이 먼저 저장해 `409 DRAFT_VERSION_CONFLICT`가 발생하면 최신 초안을 다시 읽고 변경 내용을 비교합니다.
3. 검토가 끝나면 `POST /blogs/{id}/design/publish`로 발행합니다. 응답의 `releaseNumber`와 `publicUrl`로 발행 버전과 블로그 서브도메인을 확인합니다.

## 데이터베이스 이관

[Flyway SQL](modules/persistence/src/main/resources/db/migration)은 애플리케이션 시작 시 적용되며 Hibernate는 엔티티 매핑을 검증합니다. 이미 적용한 마이그레이션은 수정하지 않습니다.

| 버전 | 변경 |
| --- | --- |
| V1–V3 | 기본 스키마와 디자인 발행 문서의 JSONB |
| V4–V5 | 게시글 조회수 요약·반영 이력·상태, 기간별 부분 인덱스 |
| V6 | 기존 초안 블록을 문서별 JSONB로 이관 |
| V7 | 블록 정의와 버전 관리 |
| V8 | 기존 `design_blocks` 테이블 제거 |
| V9 | 블로그 조회수 요약·반영 이력과 인덱스 |
| V10 | 게시글 발행 포인터에 마지막 발행 초안 버전 기록 |
| V11 | 발행 버전을 리비전으로 이동하고 게시글·초안 버전 조합에 유일성 제약 적용 |
| V12 | 블로그별 디자인 변경 버전과 발행 릴리스의 유일성 제약 적용 |

**V8은 이전 테이블을 삭제합니다.** 기존 환경에서는 이전 버전의 쓰기를 중지하고 DB와 미디어를 백업한 뒤, 복원본에서 먼저 이관하세요. 블록 개수뿐 아니라 부모 키, 속성, 미디어 참조, 발행 스냅샷과 조회수 합계를 대조합니다. 기존 실행 파일만 되돌려서는 삭제된 테이블이 복구되지 않습니다. [DB 설계](docs/database.md) · [복원본 검증](docs/testing.md)

## 검증

### 빠른 검증

```powershell
.\gradlew.bat :apps:api-user:test --tests "*PublicSearchServiceTest" --tests "*BlockPropsValidatorTest" --tests "*MediaUrlTest"
.\gradlew.bat :apps:api-user:bootJar
```

위 명령에 포함된 검색·블록·서명 URL 테스트는 총 23개입니다. 전체 `./gradlew :apps:api-user:test`에는 Spring 기동 검증도 포함됩니다. 테스트용 PostgreSQL을 준비하고 접속 대상을 확인하세요. 기동 과정에서 Flyway가 실행됩니다.

### 복제 DB에서 API와 실행계획 확인

Windows PowerShell, Docker Compose, JDK 17, Node.js 24를 준비합니다. 부하 측정 모드는 k6도 필요합니다. 실행 전 [테스트와 데이터 준비 절차](docs/testing.md)를 확인하세요.

```powershell
docker compose up -d --wait postgres
# 전용 V8 템플릿이 없을 때만 최초 한 번 실행
.\load-tests\run-suite.ps1 -Mode PrepareV8
$env:SUITE_USE_V8 = '1'
.\load-tests\run-suite.ps1 -Mode Smoke
.\load-tests\run-suite.ps1 -Mode Plans
```

벤치마크 템플릿은 블로그 5,475개와 게시글 32,850개가 있는 합성 데이터입니다. 실행마다 복제한 뒤 최신 마이그레이션을 적용합니다. 기본 앱 포트와 별개로 테스트 서버는 기본 18182를 사용합니다. 결과는 Git에서 제외한 `load-tests/results/` 아래에 생성됩니다. 원본 데이터가 있는 DB에서 시드 SQL을 직접 실행하지 마세요.

브라우저 실험은 백엔드만으로 실행할 수 없습니다. 별도 프론트의 빌드 결과 경로를 `FRONTEND_DIST`로, 설치된 playwright-core 모듈 경로를 `PLAYWRIGHT_CORE`로 지정합니다. 이 실험에는 Chrome이 필요합니다. 검색 비교는 과거 MVP 소스를 읽으므로 Git 이력이 있는 체크아웃을 사용하세요.

| 모드 | 검증 목적 |
| --- | --- |
| `Smoke`, `Plans` | 주요 API 43개 회귀 검사와 실행계획·버퍼 확인 |
| `SearchAB`, `PostListAB`, `PostDetailAB`, `DesignAB` | 검색 경계, 게시글 조회, 공개 디자인의 변경 전후 비교 |
| `DraftPlans`, `DraftMeasure`, `MigrationCheck` | 초안 저장 SQL, 블록 수별 지연과 이관 정합성 |
| `BlogCheck`, `StatsCheck` | 추천 누락분 복구와 통계 범위별 부하 |
| `MediaAB`, `PageMediaAB` | 이미지 단일 요청과 실제 브라우저 전체 표시 시간. 후자는 별도 프론트 빌드, Chrome, Playwright 필요 |

### 실험별 측정 방법

- **관리 글 목록·공개 글 상세·공개 디자인**는 테스트 전용 복제 DB와 같은 JVM에서 기존·변경 구현을 예열한 뒤 초당 10회, 구간당 10초씩 기존 → 변경 → 변경 → 기존(ABBA) 순서로 실행한 가중평균입니다. 게시글 목록은 초안 1 KiB에서 12.8%, 100 KiB에서 84.0% 단축됐습니다. 목록에 쓰지 않는 본문 크기가 영향을 미쳤습니다.
- **통합 검색**은 15초 예열 후 초당 10회, 구간당 30초씩 ABBA 순서로 비교했습니다. 요청 1,202건이 성공했고 누락은 없었습니다.
- **디자인 초안 저장**은 V5와 V6을 별도 JVM에서 V5 → V6 → V6 → V5 순으로 실행했습니다. 구간마다 15회씩 버전별 30회 측정했습니다.
- **SQL**은 PostgreSQL 실행시간입니다. 블로그 추천은 기준일을 고정하고 방식별 4회, 게시글 참조 검사는 20회씩 측정했습니다. 후자는 기존 복합 인덱스의 첫 열인 블로그 ID로 후보를 41행까지 줄였습니다. 삭제 API 전체 시간이 97.2% 줄었다는 의미는 아닙니다.
- **브라우저**는 별도 프론트 빌드와 Chrome에서 탐색 시작부터 모든 이미지가 디코딩되고 표시되는 시점까지 근사한 값입니다. 1·5·20개 조건에서 방식별 30회씩 총 180회를 비교했습니다.
- **보류한 최적화**도 있습니다. 매일 모든 글에 조회가 발생한 3년치 게시글 통계는 100개에서 평균 49.67ms, 1,000개에서 443.62ms였습니다. 임의 기간 지원을 위해 직접 집계를 유지했습니다. 장기간 조회가 빈번해지면 실제 사용 분포로 다시 판단할 항목입니다.

[초기 MVP와 1차 리팩터링의 비교 기록](https://github.com/arlen02-01/TheNounBlog/blob/e910094/README.md)에는 추천 게시글의 p95가 늘어난 실험도 남아 있습니다. 그 실험은 API p95의 회차별 중앙값입니다. 위 표의 SQL 평균과 측정 기준이 다릅니다.

## 이슈 기록

처음 읽는다면 아래 세 가지 질문에서 시작할 수 있습니다. 각 사례에서 기존 처리 흐름과 변경된 코드를 비교하고, 다른 방법을 택했을 때의 비용을 설명합니다.

| 설계 질문 | 관련 사례 |
| --- | --- |
| 사용자가 만든 페이지를 어디까지 DB에서 관리해야 할까? | [블록별 저장에서 문서 저장으로](docs/changes/04-design-jsonb.md) → [발행본 조회](docs/changes/08-public-design.md) → [이미지 접근 권한](docs/changes/11-signed-media.md) |
| 같은 조회수 데이터인데 왜 집계 방식이 다를까? | [게시글 추천의 시행착오](docs/changes/02-post-ranking.md) → [블로그 추천에 적용한 조건](docs/changes/09-blog-ranking.md) → [임의 기간 통계에서 보류한 이유](docs/changes/12-benchmarks.md) |
| 느린 API에서 무엇을 먼저 줄여야 할까? | [불필요한 집계](docs/changes/03-search-window.md) · [중복 SELECT](docs/changes/05-publication-insert.md) · [본문 전송량](docs/changes/06-post-list.md) · [조회 범위](docs/changes/10-category-scope.md) |

[12개 이슈 목록](docs/changes/README.md)에서 **문제 인식 → 가설 제시 → 시도 → 결과 → 검증** 순서로 설계 결정을 추적할 수 있습니다. 새 실험에는 [성능 이슈 양식](.github/ISSUE_TEMPLATE/performance.md)을 사용합니다.

<details>
<summary>구현 순서와 작업별 브랜치 13개</summary>

`main`은 아래 작업을 순서대로 적용한 통합본입니다. 각 브랜치는 직전 작업을 포함합니다. 문서에서 변경 이유와 검증 결과를, 브랜치에서 그 시점의 코드를 볼 수 있습니다.

| 순서 | 작업 설명 | 브랜치 |
| ---: | --- | --- |
| 1 | [소유권 검증 공통화와 상태 타입 정리](docs/changes/01-ownership-enums.md) | [refactor/01-ownership-enums](https://github.com/arlen02-01/TheNounBlog/tree/refactor/01-ownership-enums) |
| 2 | [게시글 추천의 과거 조회수 사전집계](docs/changes/02-post-ranking.md) | [perf/02-post-ranking](https://github.com/arlen02-01/TheNounBlog/tree/perf/02-post-ranking) |
| 3 | [통합 검색의 전체 건수 조회 제거](docs/changes/03-search-window.md) | [perf/03-search-window](https://github.com/arlen02-01/TheNounBlog/tree/perf/03-search-window) |
| 4 | [디자인 초안 JSONB 저장과 블록 정의 검증](docs/changes/04-design-jsonb.md) | [feat/04-design-jsonb](https://github.com/arlen02-01/TheNounBlog/tree/feat/04-design-jsonb) |
| 5 | [최초 발행 시 중복 SELECT 제거](docs/changes/05-publication-insert.md) | [perf/05-publication-insert](https://github.com/arlen02-01/TheNounBlog/tree/perf/05-publication-insert) |
| 6 | [관리 게시글 목록을 5개 컬럼으로 제한](docs/changes/06-post-list.md) | [perf/06-post-list](https://github.com/arlen02-01/TheNounBlog/tree/perf/06-post-list) |
| 7 | [공개 게시글 상세의 발행본 조회 통합](docs/changes/07-public-post.md) | [perf/07-public-post](https://github.com/arlen02-01/TheNounBlog/tree/perf/07-public-post) |
| 8 | [공개 페이지와 모달의 스냅샷 조회 통합](docs/changes/08-public-design.md) | [perf/08-public-design](https://github.com/arlen02-01/TheNounBlog/tree/perf/08-public-design) |
| 9 | [블로그 추천에 기간별 요약과 복구 적용](docs/changes/09-blog-ranking.md) | [perf/09-blog-ranking](https://github.com/arlen02-01/TheNounBlog/tree/perf/09-blog-ranking) |
| 10 | [카테고리 삭제 참조 검사를 블로그 범위로 제한](docs/changes/10-category-scope.md) | [perf/10-category-scope](https://github.com/arlen02-01/TheNounBlog/tree/perf/10-category-scope) |
| 11 | [공개 이미지 URL 발급과 파일 조회 분리](docs/changes/11-signed-media.md) | [feat/11-signed-media](https://github.com/arlen02-01/TheNounBlog/tree/feat/11-signed-media) |
| 12 | [격리 DB 기반 API 회귀·부하 테스트와 실행계획 수집](docs/changes/12-benchmarks.md) | [test/12-benchmarks](https://github.com/arlen02-01/TheNounBlog/tree/test/12-benchmarks) |
| 13 | [백엔드 실행 가이드와 최적화 결과 정리](docs/changes/13-backend-guide.md) | [docs/13-backend-guide](https://github.com/arlen02-01/TheNounBlog/tree/docs/13-backend-guide) |

</details>

## 남은 검증과 확장

- 동시 사용자 증가에 따른 처리량, p95·p99, DB 커넥션 풀과 CPU·메모리 사용량을 함께 측정해야 합니다. 위 실험만으로 운영 수용량을 판단할 수 없습니다.
- 다중 서버의 동시 집계와 월간 예약 실행, 블로그 생성 한도 경합은 추가 검증 대상입니다.
- 현재 파일 저장소와 URL 발급은 로컬 구현입니다. S3 도입 시 `MediaStorage`와 `MediaUrlProvider` 구현을 교체할 수 있습니다.

## 관련 문서

- [MVP 요구사항](SPEC.md)
- [모듈 구조](docs/architecture.md)
- [도메인 규칙](docs/domain.md)
- [API 계약](docs/api-convention.md)
- [보안 정책](docs/security.md)
- [테스트 절차](docs/testing.md)

설계 검토, 구현, 회귀 테스트와 측정 정리에 OpenAI Codex를 사용했습니다. 작업 기준은 [저장소 작업 규칙](AGENTS.md)에 기록했습니다.
