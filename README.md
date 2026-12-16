# Noun Blog

개인 블로그 플랫폼의 백엔드 초기 골격입니다. Java 17, Spring Boot, Gradle Wrapper, PostgreSQL 17, Flyway를 사용합니다.

## 로컬 Docker 실행

```powershell
docker compose up --build -d
docker compose logs api-user
```

기본 로컬 포트는 앱 8080, PostgreSQL 5432입니다. 바꾸려면 루트의 `.env.example`을 `.env`로 복사해 설정합니다. 예제 계정 정보는 로컬 개발용입니다.

앱 시작 시 Flyway가 스키마를 적용하고 Hibernate가 엔티티 매핑을 검증합니다. 현재 공개 HTTP API는 없습니다. 정상 시작은 앱 로그로 확인합니다.

```powershell
docker compose down
```

서비스를 내려도 PostgreSQL 데이터는 Docker 볼륨에 보존됩니다.

- [MVP 요구사항](SPEC.md)
- [아키텍처](docs/architecture.md)
- [데이터베이스](docs/database.md)
- [기동 테스트](docs/testing.md)
