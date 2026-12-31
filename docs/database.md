# 데이터베이스

PostgreSQL 17과 Flyway를 사용한다. V1은 핵심 13개를 생성하고, V2는 나머지 12개를 추가하여 업무 테이블 총 25개를 구성한다. 마이그레이션 파일은 `modules/persistence/src/main/resources/db/migration`에 있다.

| 범위 | 영역 | 테이블 |
| --- | --- | --- |
| 핵심 | 계정·블로그 | `users`, `topics`, `blogs`, `blog_settings`, `media_assets` |
| 핵심 | 디자인 | `design_documents`, `design_drafts`, `block_definitions`, `design_releases`, `design_release_documents`, `blog_publications` |
| 핵심 | 게시글 | `post_categories`, `posts` |
| 추가 | 인증·슬롯 | `auth_identities`, `blog_slot_orders`, `blog_slot_entitlements` |
| 추가 | 분류 | `blog_topic_links`, `tags`, `post_tag_links` |
| 추가 | 발행·댓글 | `post_revisions`, `post_publications`, `post_comments` |
| 추가 | 통계 | `visit_events`, `blog_daily_stats`, `post_daily_stats` |
| V4 | 게시글 조회수 집계 | `post_view_summary`, `post_view_aggregation_history`, `aggregation_status` |

V5는 `post_view_summary`에 `views_6d > 0`, `views_29d > 0` 조건의 부분 인덱스를 각각 생성한다. 두 인덱스의 키는 `post_id`이고 해당 기간의 조회수를 INCLUDE로 저장한다. 어제까지 집계가 완료된 경우에만 기간별 양수 행을 오늘의 일별 통계와 FULL OUTER JOIN한다. 집계가 지연되면 원본 일별 통계를 사용한다.

JSON은 `jsonb`, 시각은 밀리초 정밀도의 `timestamp with time zone`을 사용한다. 디자인 공개 포인터는 같은 블로그의 릴리스만, 게시글 공개 포인터는 같은 게시글의 리비전만 참조한다.

V2는 기존 대표 토픽을 연결 테이블로 옮기고, 기존 게시글 발행 스냅샷을 리비전 1과 공개 포인터로 옮긴다. `summary_snapshot`으로 기존 발행 요약을 보존하고, `posts.draft_version`은 향후 초안 충돌 검사용으로 유지한다. 기존 발행 데이터에 제목이나 본문이 빠져 있으면 마이그레이션을 중단한다.

블록의 대상 문서와 자산, 게시글의 태그가 같은 블로그에 속하는지 확인하는 규칙은 해당 서비스 구현 시 적용한다.

## V6 디자인 초안 블록 저장

`design_drafts.blocks_json`은 문서 단위의 평면 JSONB 배열이다. 빈 초안은 빈 배열을 사용한다. 블록 키는 문서 안에서 고유하고 부모는 같은 배열의 parentKey로 나타낸다. 저장 시 서버에서 키, 부모, 순환, 스키마, 미디어 및 문서 참조와 속성 규칙을 확인하고 기존 버전이 일치하는 행에서 캔버스와 블록, 버전을 함께 갱신한다. 삭제 검사에서는 같은 블로그의 다른 활성 문서 초안에서 OPEN_MODAL 또는 NAVIGATE로 연결한 대상을 찾는다.

V6는 기존 design_blocks를 sort_order와 design_block_id 순으로 배열화하고 부모 ID를 키로 바꾼다. 발행본과 기존 행은 보존한다. 기존 행은 이관 시점의 사본이며 V6 저장 이후 동기화되지 않는다. 이관 중 V5 쓰기를 중단하고 백업을 확보한다. V6에서 편집한 후에는 구버전 앱만 재배포하면 이전 데이터가 표시될 수 있어 복구 시 역이관 또는 백업 복구 계획이 필요하다.

새 블록의 외부 참조는 JSONB 내부에 있어 기존 행의 외래키 보호를 받지 않는다. 미디어와 문서 삭제 경로를 추가할 때 같은 블로그의 저장 및 삭제를 직렬화하고 최신 초안 참조를 확인한다. DB 직접 수정은 애플리케이션 검증을 우회한다.

## V7 블록 정의

block_definitions는 관리자 제공 프리셋의 버전별 원본이다. code와 version 쌍이 고유하며 코드별 활성 버전은 최대 한 개다. 기존 렌더러 6개를 같은 코드의 버전 1로 등록한다. renderer_type은 실행 가능한 렌더러를 제한한다. 버전, 코드, 렌더러, 기본값, 스키마, 자식 허용 정책은 수정하지 않는다. 동작 변경은 한 트랜잭션에서 기존 버전을 비활성화하고 새 버전을 등록한다. 과거 정의 삭제와 동작 변경은 트리거로 막는다.

props_schema는 객체별 허용 키를 명시하는 제한된 규칙이다. type은 object, array, integer, number, boolean, string을 지원한다. properties, additionalProperties=false, required, enum, maxLength, minimum, maximum, items, maxItems와 자체 색상 형식 hex-color를 지원한다. 임의의 스크립트나 전체 JSON Schema 사양을 지원하지 않는다. 정의 등록 후 목록 API에서 기본값 검증을 확인한다. 신규 렌더러와 속성의 동작은 프론트 구현이 필요하다.

V5의 design_blocks 엔티티와 리포지토리는 제거했다. V7까지 과거 행을 보존했다.

## V8 구형 design_blocks 제거

V6에서 배열로 이관한 데이터를 V7 이후에는 design_drafts.blocks_json에서 관리한다. V8은 design_blocks만 제거한다. 이후 삭제되거나 수정된 블록을 되살리지 않기 위해 이전 행을 다시 복사하지 않는다. CASCADE를 사용하지 않는다.

V5 앱이 동작 중인 DB에는 직접 DROP을 실행하지 않는다. 쓰기를 중단하고 최신 백업을 복원 검증한 뒤 V8을 포함한 앱으로 전환한다. V6 또는 V7 구간에 구버전 쓰기가 있었다면 해당 데이터를 먼저 대조해야 한다. V8에서 구버전 앱으로 복귀하려면 별도의 복구 절차가 필요하다.

## V9 블로그 조회수 집계

blog_view_summary는 블로그별로 서울 기준 어제까지 6일·29일·전체 조회수를 보관한다. blog_view_aggregation_history는 최근 29일간 반영한 원본 수치다. aggregation_status의 BLOG_VIEW 행 잠금으로 게시글과 독립적으로 실행한다. 최초 실행 시 원본으로 초기화하고, 이후 누락 날짜를 순서대로 처리한다. 차감할 날짜의 이력이 다르면 해당 블로그만 직전 집계일까지 재계산한다. 매월 1일 01시에는 전체 합계를 대조하고 불일치 블로그를 복구한다.

서버 시작과 매일 00:05에 실행하고 실패하면 00:10, 00:15에 재시도한다. 오늘은 직접 조회한다. 나머지 기간은 집계 완료일이 어제인 경우에만 오늘 수치를 합산한다. 상태 누락이나 지연 시 같은 SQL에서 원본을 직접 집계한다. 공개 조건과 동점 순서는 기존과 같다. 6일·29일 양수 부분 인덱스와 원본 0건 부분 인덱스로 조회수가 0인 기록과 기록이 없는 경우를 구분한다.

## V10 게시글 발행 버전

`post_publications.published_draft_version`은 현재 공개 리비전을 만들 때의 작업본 버전이다. 게시글 행의 쓰기 잠금은 발행 순서를 보장하지만, 기존에는 대기한 요청도 매번 다음 리비전을 생성했다. 이제 잠금 획득 후 발행 버전이 현재 작업본 버전과 같으면 리비전과 공개 포인터를 쓰지 않는다. 이력 번호와 작업본 버전은 여러 번 저장한 후 한 번만 발행할 수 있으므로 서로 다를 수 있다.

이전 데이터에는 버전 정보가 없다. 현재 리비전과 제목·요약·JSONB 본문이 모두 같으면 현재 버전을 발행된 것으로 간주한다. 수정 후 같은 내용으로 되돌린 경우도 포함한다. 다르면 NULL을 유지하고 다음 발행에서 기록한다. 기존 이력은 삭제하지 않는다. 이관 중에는 이전 버전 서버의 쓰기를 중지한다.

## V11 게시글 리비전별 초안 버전

V10에서는 공개 포인터를 바꾸면 이전 리비전의 초안 버전을 추적할 수 없었다. V11은 포인터가 가리키는 리비전에 V10의 버전을 복사하고 `post_publications.published_draft_version`을 제거한다. 작업본 버전을 알 수 없는 과거 리비전은 NULL로 남기고 기존 이력은 보존한다. 이관 전에 이전 서버의 쓰기를 중지해야 한다.

새 발행본은 `post_revisions.draft_version`을 기록한다. `UNIQUE (post_id, draft_version)`으로 같은 글의 동일 버전 중복을 방지한다. PostgreSQL은 NULL인 과거 행을 여러 개 허용한다. 발행 시 게시글 행을 잠근 뒤 해당 버전의 리비전 ID를 조회한다. 이미 존재하면 본문 복사 없이 재사용하고 공개 포인터가 다를 때만 다시 연결한다.
