# 아키텍처

Spring Boot와 PostgreSQL 기반 모듈러 모놀리스다.

- `apps:api-user`는 애플리케이션 실행과 모듈 조립을 담당한다.
- `modules:persistence`는 JPA 엔티티와 Flyway 마이그레이션을 관리한다.
- `modules:domain`과 `modules:common`은 이후 도메인과 공용 코드의 추가를 위한 Gradle 모듈 골격이다.

앱이 시작되면 Flyway가 스키마를 적용하고 Hibernate가 엔티티 매핑을 검증한다. 엔티티의 참조는 ID로 매핑하고 외래 키는 PostgreSQL이 검증한다.

기능을 추가할 때 HTTP DTO는 JPA 엔티티와 분리한다. 유스케이스에서 소유권과 트랜잭션 경계를 관리한다. 설계 상세는 [도메인 규칙](domain.md)과 [데이터베이스](database.md)를 따른다.

- `modules:web-error`는 HTTP 오류 응답 규칙을 제공한다. `apps:api-user`가 의존하며, `apps:api-admin`을 추가할 때도 같은 모듈에 의존한다.

공개 이미지 URL 발급은 api-user의 PublicMediaUrls가 미디어 메타데이터를 일괄 조회한 후 MediaUrlProvider에 위임한다. MediaStorage는 파일 입출력만 담당한다. 로컬은 LocalMediaUrlProvider와 LocalMediaController가 발급과 검증을 맡는다. 향후 S3로 옮길 때 저장소와 발급 구현을 함께 교체하고 프론트는 반환받은 URL을 사용한다.
