# 테스트

로컬 PostgreSQL을 띄운 뒤 Gradle Wrapper로 기동 테스트를 실행한다.

```powershell
docker compose up -d --wait postgres
.\gradlew.bat :apps:api-user:test
```

기동 테스트는 Spring 컨텍스트를 준비하면서 PostgreSQL 연결, Flyway 마이그레이션, Hibernate 매핑 검증을 수행한다. Compose 기본값을 바꿨다면 테스트 프로세스에도 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`를 지정한다.
