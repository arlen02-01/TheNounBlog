# 데이터베이스

PostgreSQL 17과 Flyway를 사용한다. V1은 핵심 13개를 생성하고, V2는 나머지 12개를 추가하여 업무 테이블 총 25개를 구성한다. 마이그레이션 파일은 `modules/persistence/src/main/resources/db/migration`에 있다.

| 범위 | 영역 | 테이블 |
| --- | --- | --- |
| 핵심 | 계정·블로그 | `users`, `topics`, `blogs`, `blog_settings`, `media_assets` |
| 핵심 | 디자인 | `design_documents`, `design_drafts`, `design_blocks`, `design_releases`, `design_release_documents`, `blog_publications` |
| 핵심 | 게시글 | `post_categories`, `posts` |
| 추가 | 인증·슬롯 | `auth_identities`, `blog_slot_orders`, `blog_slot_entitlements` |
| 추가 | 분류 | `blog_topic_links`, `tags`, `post_tag_links` |
| 추가 | 발행·댓글 | `post_revisions`, `post_publications`, `post_comments` |
| 추가 | 통계 | `visit_events`, `blog_daily_stats`, `post_daily_stats` |

JSON은 `jsonb`, 시각은 밀리초 정밀도의 `timestamp with time zone`을 사용한다. 디자인 공개 포인터는 같은 블로그의 릴리스만, 게시글 공개 포인터는 같은 게시글의 리비전만 참조한다.

V2는 기존 대표 토픽을 연결 테이블로 옮기고, 기존 게시글 발행 스냅샷을 리비전 1과 공개 포인터로 옮긴다. `summary_snapshot`으로 기존 발행 요약을 보존하고, `posts.draft_version`은 향후 초안 충돌 검사용으로 유지한다. 기존 발행 데이터에 제목이나 본문이 빠져 있으면 마이그레이션을 중단한다.

블록의 대상 문서와 자산, 게시글의 태그가 같은 블로그에 속하는지 확인하는 규칙은 해당 서비스 구현 시 적용한다.
