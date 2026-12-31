# 테스트

로컬 PostgreSQL을 띄운 뒤 Gradle Wrapper로 기동 테스트를 실행한다.

```powershell
docker compose up -d --wait postgres
.\gradlew.bat :apps:api-user:test
```

기동 테스트는 Spring 컨텍스트를 준비하면서 PostgreSQL 연결, Flyway 마이그레이션, Hibernate 매핑 검증을 수행한다. Compose 기본값을 바꿨다면 테스트 프로세스에도 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`를 지정한다.

## 추천 API 성능 측정

저장소 루트의 Windows PowerShell에서 Docker Compose PostgreSQL, Gradle Wrapper, k6를 사용한다. 위의 DB 계정 설정을 사용하며 접속 주소는 Compose의 로컬 PostgreSQL 포트와 전용 DB 이름으로 고정한다. 8080과 8081은 비워 둔다. 이미 실행 중인 서버는 재사용하거나 종료하지 않는다.

```powershell
docker compose up -d --wait postgres
foreach ($period in @('TODAY', 'LAST_7_DAYS', 'LAST_30_DAYS', 'ALL_TIME')) {
    .\load-tests\run-api.ps1 -Path "/public/posts/popular?period=$period"
}
```

각 호출마다 다음 단계가 실행된다.

1. 같은 PostgreSQL 인스턴스에 전용 DB `thenounblog_benchmark`가 없으면 생성한다. 최초 실행 계정은 DB 생성 권한이 필요하다. 이 이름을 개발 DB로 사용하지 않는다.
2. P6Spy 서버를 기동해 Flyway를 적용한다. `load-tests/seed-3-year.sql`은 DB 이름과 Flyway V1부터 V5, V6, V7 또는 V8까지의 이력을 확인한 뒤 트랜잭션에서 업무 테이블과 시퀀스를 초기화한다. 전용 DB의 이전 업무 데이터는 삭제된다. Flyway 이력은 유지하고 `POST_VIEW`의 마지막 집계일은 NULL로 초기화한다.
3. 서울 기준 오늘부터 1,094일 전까지 하루에 블로그 5개와 게시글 30개를 생성한다. 고정 해시 시드와 상대 날짜로 방문 분포를 재현한다. 건수와 공개 조건을 검증하고 ANALYZE를 수행한다.
4. 같은 전용 DB로 일반 서버를 시작해 최초 집계를 실행한다. 서울 기준 어제까지 집계가 완료되기를 최대 120초 기다린다. 원본과 비교한 6일·29일·전체 누적값 및 최근 29일 이력의 불일치 건수를 TXT에 기록한다. 불일치가 있으면 측정을 중단한다. P6Spy 단건 요청 후 k6를 초당 10회씩 기본 60초 실행한다. 실행한 서버는 종료하고 DB는 다음 실행 전까지 유지한다.
5. `/public/posts/popular`는 k6가 끝나면 P6Spy에 기록된 단일 조회 SQL의 날짜 파라미터(일별 통계 쿼리 3곳, 집계 쿼리 2곳)에 시드 기준일과 요청 기간을 적용한다. 전용 DB의 읽기 전용 트랜잭션에서 `EXPLAIN (ANALYZE, BUFFERS)`로 다시 실행하고 같은 TXT에 저장한다. 이 계획은 부하 종료 후 별도 실행한 결과이므로 k6 요청의 실행 시간과 구분한다. 날짜 조건이나 바인딩 순서가 바뀌면 `Get-PopularPostPlan`도 확인한다.
6. `load-tests/results/<API 이름>/`의 번호별 TXT에서 데이터 범위, 오늘·7일·30일·전체 게시글 통계 행 수, SQL, HTTP p95, 실패율과 누락 요청 수를 확인한다.

짧은 동작 확인에는 PowerShell의 `$env:DURATION = '2s'`를 사용하고 완료 후 `Remove-Item Env:DURATION`으로 해제한다. 성능 비교는 동일한 부하 조건으로 다시 측정한다. 서울 자정을 넘긴 실행은 날짜가 달라질 수 있으므로 재실행한다.

## 디자인 중복 발행

```powershell
.\load-tests\run-suite.ps1 -Mode DesignRace -Cycles 12
```

빈 임시 DB에서 홈, 페이지, 모달을 편집하며 디자인 버전별로 발행 3건을 동시에 보내고 메모를 바꿔 재시도한다. 편집용 제목 변경과 오래된 초안 저장 실패는 버전을 증가시키지 않아야 한다. 페이지 경로 변경과 모달 삭제는 새 발행본에 반영돼야 한다. 마지막으로 공개 포인터를 최초 릴리스로 돌리고 재발행해 최신 릴리스 ID가 유지되는지 확인한다. 12회 저장 기준 발행 요청 72건에 릴리스 17개를 기대한다.

## 게시글 중복 발행

```powershell
.\load-tests\run-suite.ps1 -Mode PublishRace -Cycles 12
```

빈 임시 DB에서 한 글의 초안 버전마다 발행 3건을 병렬 요청하고 1건을 재시도한다. 최초 발행 시각과 응답 일치, 버전당 리비전 한 건, 재시도 시 공개 포인터와 갱신 시각 유지, 수정 전후 공개 제목을 확인한다. 12개 버전 기준 48건을 요청한 후 DB에서 첫 리비전으로 공개 포인터를 돌린다. 최신 초안을 다시 3회 동시 발행해 원래 최신 리비전으로 연결되는지 확인한다. 총 51건에 리비전 12개가 기대값이다. 별도로 동일 글의 초안 버전을 중복 기록할 때 유일성 제약이 거부하는지도 확인한다.

## 카테고리 삭제 동시성

```powershell
.\load-tests\run-suite.ps1 -Mode CategoryRace -Cycles 12
```

빈 임시 DB에 마이그레이션을 적용하고 같은 블로그에서 삭제와 게시글 생성·수정·하위 카테고리 생성을 각각 12회 병렬 요청한다. 별도로 각 조합에서 삭제 우선과 참조 우선을 한 번씩 실행한다. 삭제 성공 시 참조 요청은 422, 참조 성공 시 삭제는 409여야 한다. 마지막에 DB의 남은 부모 카테고리 ID와 실제 참조 목록을 대조한다. 결과는 실행 폴더의 `category-race.json`에 저장한다. 음수 i는 순차 대조군이다.

## 사용자 API 43개 성능 수집

저장소 루트에서 로컬 Compose PostgreSQL, 연결이 없는 V5, V6, V7 또는 V8 전용 DB `thenounblog_benchmark`(게시글 일별 통계 721,827행), JDK, Node.js 24, k6가 필요하다. 18182 포트를 비워 둔다.

```powershell
.\load-tests\run-suite.ps1 -Mode Smoke
.\load-tests\run-suite.ps1 -Mode Plans
.\load-tests\run-suite.ps1 -Mode Measure -Duration 60 -Cycles 100
node load-tests/summarize-suite.cjs <Measure결과폴더> <Plans결과폴더>
```

- 실행별로 임의의 이름을 가진 DB 복제본을 만든다. 서울 기준 날짜가 다르면 복제본만 다시 시딩한다. 정상 종료 시 실행 전용 서버와 복제본을 정리한다. 강제 중단 시 잔여 리소스를 확인한다.
- Smoke는 신규 계정으로 인증, 디자인, 발행, 게시글, 통계, 삭제와 로그아웃을 확인한다. Plans는 PostgreSQL auto_explain으로 같은 흐름의 실행계획과 버퍼 사용량을 남긴다. 실행계획 수는 관측된 SQL 수이며 계획에 표시된 미실행 분기도 스캔 노드 개수에 포함된다.
- Measure는 조회 23개를 각각 초당 10건씩 순서대로 호출한다. 기본 예열 15초 후 60초를 집계한다. 쓰기 20개는 5회 예열 후 100회 순차 실행한다. GET은 k6 요청 시간, 쓰기는 Node.js에서 응답 본문 수신까지의 시간이다. 쓰기의 처리량 한계는 측정하지 않는다.
- 검색은 Benchmark 전체 검색 첫 페이지, 인기 목록은 최근 7일이다. 개별 블로그는 새 계정의 소규모 데이터로 홈 50블록, 게시글 1개를 사용한다. 통계 조회는 최근 30일이다.
- 결과는 `load-tests/results/api-suite` 아래에 저장한다. 같은 데이터 조건의 두 결과 폴더를 인자로 넘기면 Measure 폴더에 summary.csv를 만든다. SQL 시간은 별도 진단 실행 1회의 합계다. 조회별 CPU는 JVM 누적 CPU 시간의 차이를 경과 시간으로 나눈 값으로 코어 하나가 100%다. RSS는 약 0.5초 단위로 관측한 프로세스 상주 메모리다. 쓰기 자원 사용량은 예열을 포함한 묶음으로 출력한다.

### 검색 페이지 경계와 응답시간 재측정

PowerShell에서 아래와 같이 실행하면 3년치 복제본으로 검색 범위, 마지막 페이지, 범위 초과를 검증한 뒤 검색만 부하 측정한다. 다른 API는 준비 과정에서만 호출한다. 검색 단독 결과는 reads.json에서 확인하며 전체 API 집계 스크립트의 입력으로 쓰지 않는다.

```powershell
$env:SUITE_SEARCH_ONLY = '1'
try {
    .\load-tests\run-suite.ps1 -Mode Measure
} finally {
    Remove-Item Env:SUITE_SEARCH_ONLY
}
```

검색 변경 시 백엔드 루트에서 `.\gradlew.bat :apps:api-user:test --tests com.arlen.api_user.PublicSearchServiceTest`, 프론트 루트에서 `node --test search-pagination.test.mjs`와 `npm.cmd run build`를 실행한다. 이후 검색 전용 검증으로 입력 오류, 노출 범위, 정렬과 페이지 간 중복을 확인하고 공통 흐름에 영향이 있으면 전체 Smoke도 실행한다.

### 검색 변경 전후 교차 측정

`.\load-tests\run-suite.ps1 -Mode SearchAB -Duration 30`을 저장소 루트에서 실행한다. Git 커밋 `da59b9f6`의 검색 구현을 테스트 전용 임시 경로에서 별도 클래스명으로 컴파일한다. 두 구현은 같은 JVM, 연결 풀, 복제 DB를 사용한다. 기존 구현 A는 테스트 서버에서만 baseline 파라미터로 구분한다.

- 통합, 블로그, 게시글, 마지막 페이지와 범위 초과 요청에 대해 검색 항목과 순서, 다음 페이지 여부를 비교한다.
- Benchmark 통합 검색 첫 페이지를 각 15초 예열한 뒤 초당 10건으로 A-B-B-A 순서로 측정한다. Duration은 구간별 초다. 비교 중에는 다른 부하를 피한다.
- comparison.json의 구간별 HTTP 시간과 SQL 수를 확인한다. sqlMsPerRequest는 복제 DB의 PostgreSQL execute 로그 합계를 성공 요청 수로 나눈 값이다. 예상한 문장 수와 다르면 해당 필드는 생략된다. DB 실행 외 시간에는 바인딩, 네트워크, 애플리케이션 처리가 포함될 수 있다.
- DB 로그 수집도 비용이 들기 때문에 이전의 별도 측정과 절대 시간을 직접 비교하지 않는다. 구간별 p95의 평균은 전체 요청의 p95가 아니다.

### 디자인 작업본 저장 회귀 및 성능 검증

```powershell
.\load-tests\run-suite.ps1 -Mode DraftPlans
.\load-tests\run-suite.ps1 -Mode DraftMeasure -Cycles 30
```

전용 복제 DB에서 신규 계정, 블로그, 홈 문서, 모달, 이미지 하나를 준비한다. load-tests/draft-cases.cjs는 실패 요청 뒤 이전 버전과 데이터가 보존되는지 확인하고, 정상 저장마다 다시 조회해 키별 부모 관계, 레이아웃, 속성 JSON, 미디어, 액션, 캔버스와 버전을 대조한다.

- DraftPlans는 각 사례를 한 번 실행하여 draft-sql.csv에 전체 관측 SQL 수, design_blocks의 INSERT, UPDATE, DELETE 수와 전체 SQL 실행시간 합계를 남긴다. plan-NN.txt는 사례별 원본이다.
- DraftMeasure는 실행계획 로깅 없이 3회 예열 후 지정한 횟수만큼 순차 반복한다. cases.csv의 ID로 endpoints.csv와 draft-samples.json을 연결한다. ID 1~15의 HTTP 시간은 PUT 요청부터 응답 본문 수신까지다. 저장 결과를 검증하는 GET은 해당 ID에 100을 더해 별도 측정한다.
- DraftPlans는 V5 복제본에 이관용 데이터를 넣고 V8까지 적용 후 부모 키, 액션, 미디어, 레이아웃, 빈 배열, 구 테이블 제거와 발행본 보존을 확인한다. 이미 V6 이상인 경우 이관 검증은 건너뛴다. Smoke는 동시 저장 충돌과 참조 중인 모달 삭제 제한 및 발행본 독립성을 검사한다.
- storage.txt는 스키마 버전과 300블록의 pg_column_size 값이다. V5는 기존 블록 행의 합, V6 이상은 배열 컬럼 크기다. 전체 테이블과 인덱스 용량과는 다르다. wal-bytes.txt는 측정 루프 전후 PostgreSQL 클러스터 전체 WAL 위치 차이로 준비 저장과 다른 세션의 영향이 포함될 수 있다.
- insert-N은 텍스트 블록만, insert-media-50은 이미지 1개와 텍스트 49개를 사용한다. 계층형 사례는 부모 1개와 자식 49개를 자식부터 저장한다. 두 모드의 시간은 별도 실행에서 측정하므로 HTTP 시간과 SQL 시간을 직접 차감해 네트워크 지연을 추정하지 않는다.

### 블록 정의 회귀 검증

Smoke는 load-tests/block-definitions.cjs로 복제본에서만 정의를 추가하고 교체한다. 로그인 여부, 기본값, 기존 예외 보존, 새 속성과 부모 제한, 버전 불일치, 비활성화 후 기존 블록의 편집과 발행, 신규 배치 차단, 실패 후 이전 상태 유지를 검사한다. 새 목록은 API 번호 43이다. DraftPlans에서는 텍스트 블록 10~300개가 모두 정의 조회 1회를 포함한 SQL 6건인지 확인한다. 프론트 루트에서 `node --test --test-concurrency=1 block-definitions.test.mjs search-pagination.test.mjs`와 `npm.cmd run build`를 실행한다.

### V8 재현

- `-Mode PrepareV8`은 빈 임시 DB에 V8까지 마이그레이션을 적용한 뒤 서울 기준 3년치 데이터를 생성하고 검증한다. 결과는 thenounblog_benchmark_v8이다. 이미 있으면 덮어쓰지 않는다. 기본 thenounblog_benchmark는 보존한다.
- `-Mode MigrationCheck`는 환경 변수 SUITE_RESTORED_DB에 지정한 noun_verify_ 접두사의 별도 V5 복원본을 복제한다. 사용자, 문서, 통계 건수와 조회수 합계, 블록 내용, 초안 메타데이터 및 발행 문서의 이관 전후 일치를 검증한다. 이 절차는 V5 기준이다.
- 아래 명령은 별도 PowerShell 세션에서 실행한다. V7은 기존 V5 벤치마크 복제본을 V7까지만 올린다. V8은 새 V8 벤치마크를 복제한다. 각 구간에서 cases.csv의 같은 ID에 해당하는 draft-samples.json 원시 표본을 버전별로 합쳐 비교한다.

```powershell
& {
    try {
        foreach ($v in 7,8,8,7) {
            $env:SUITE_USE_V8 = if ($v -eq 8) { '1' } else { '0' }
            $env:SUITE_TARGET_V7 = if ($v -eq 7) { '1' } else { '0' }
            .\load-tests\run-suite.ps1 -Mode DraftMeasure -Cycles 15
        }
        $env:SUITE_USE_V8 = '1'
        $env:SUITE_TARGET_V7 = '0'
        $env:SUITE_DESIGN_ONLY = '1'
        foreach ($mode in 'Smoke','DraftPlans','Plans','Measure') {
            .\load-tests\run-suite.ps1 -Mode $mode
        }
    } finally {
        Remove-Item Env:SUITE_USE_V8,Env:SUITE_TARGET_V7,Env:SUITE_DESIGN_ONLY -ErrorAction SilentlyContinue
    }
}
```

SUITE_DESIGN_ONLY는 Measure의 부하 측정을 초안 조회와 블록 정의 목록으로 제한한다. SUITE_SEARCH_ONLY와 동시에 지정하지 않는다.

## 공개 게시글 상세 조회 비교

V8 벤치마크 DB가 있는 환경에서 PowerShell로 `$env:SUITE_USE_V8='1'` 설정 후 `.\load-tests\run-suite.ps1 -Mode PostDetailAB -Duration 10`을 실행한다. 복제 DB와 같은 JVM에서 기존 개별 조회(A)와 JOIN Projection(B)을 비교한다. 테스트 전용 baseline 경로는 임시 클래스에만 포함된다.

발행 본문은 약 1 KiB로 유지하고 초안만 1, 10, 100 KiB로 바꾼다. 각 방식 5초 예열 후 ABBA 순으로 초당 10회 요청한다. comparison.json에서 warm이 false인 구간만 요청 수로 가중 평균한다. 비공개·삭제·미존재 블로그, 삭제·미발행·미존재 게시글, 발행 포인터 누락의 404 코드와 정상 응답, 게시글 조회수 증분을 확인한다. 별도 Plans 모드의 plan-31.txt에서 SELECT 2회와 통계 기록 2회를 확인한다.

## 블로그 추천 집계 검증

V8 템플릿이 있다면 PowerShell에서 `$env:SUITE_USE_V8='1'` 설정 후 `.\load-tests\run-suite.ps1 -Mode BlogCheck`를 실행한다. 독립 복제 DB에 V9를 적용하고 초기 요약·이력과 네 기간 API를 원본과 대조한다. 테스트 전용 복제본의 블로그 통계를 경계일·동점·0건·오늘만 존재하는 사례로 교체하고 집계 지연 시 직접 조회와 재기동 시 이틀 증분 및 손상 이력 복구를 확인한다.

execution.json은 고정된 서울 기준일로 EXPLAIN ANALYZE를 실행한 DB 실행시간(ms)이다. 기존 직접 집계 A와 새 쿼리 B를 각각 한 번 예열하고 ABBA 순서로 두 번 반복한다. 전체 HTTP 지연시간과는 구분한다. Plans 모드 plan-39.txt에서 실제 API 실행계획을 확인한다.

## 공개 디자인 조회 비교

V8 템플릿에서 `$env:SUITE_USE_V8='1'` 설정 후 `.\load-tests\run-suite.ps1 -Mode DesignAB -Duration 10`을 실행한다. 복제 DB에서 테스트 서버 전용 기존 구현 A와 JOIN Projection B의 홈·일반 경로·모달 응답, 미발행·삭제·비공개·문서 유형 불일치의 오류 코드 및 조회수 증분을 비교한다. 페이지 50개, 모달 3개, 재발행한 페이지 300개 블록을 대상으로 각 방식 5초 예열 후 10 RPS로 ABBA 순서로 실행한다. comparison.json의 warm=false 구간을 요청 수로 가중 평균한다. 별도 Plans 모드 plan-20.txt와 plan-22.txt에서 조회 SQL 수를 확인한다.

## 블로그 규모별 통계 조회

V8 템플릿이 있는 환경에서 PowerShell로 `$env:SUITE_USE_V8='1'` 설정 후 `.\load-tests\run-suite.ps1 -Mode StatsCheck -Cycles 30`을 실행한다. 전용 복제 DB의 한 블로그에서 게시글 100개와 1,000개에 1,095일간 매일 조회가 발생하는 조건을 만든다. 블로그 개요는 하루 한 행이므로 100개 조건에서 측정한다.

30·365·1,095일 범위별 인증 HTTP 요청을 순방향과 역방향으로 번갈아 한 번에 하나씩 실행한다. 조건별 예열 5회를 제외하고 응답 본문 파싱까지의 평균과 p95를 stats.json에 저장한다. 일자별 합과 게시글별 합계·동점 순서를 검증한다. plan-*.txt는 API 조회문에 같은 조건을 넣어 별도로 실행한 EXPLAIN ANALYZE 결과다. 운영 트래픽의 동시성이나 실제 조회 분포는 반영하지 않는다.

## 공개 이미지 서명 URL

- `gradlew.bat :apps:api-user:test --tests "*MediaUrlTest"`로 299초·300초 경계, 서명 키 변경, 변조, 비이미지 제외, 중복 ID 제거를 검증한다.
- `load-tests/run-suite.ps1 -Mode Plans`는 기존 43개 API와 별도로 페이지·모달에서 받은 서명 URL로 원본 이미지 바이트를 확인하고 해당 요청의 SQL이 관측되면 실패한다. signed-media.txt에 결과를 남긴다.
- `load-tests/run-suite.ps1 -Mode MediaAB -Cycles 100`은 복제 DB에서 기존 URL과 서명 URL의 이미지 GET만 순차 교차 측정한다. 각 5회 예열 후 media.json에 소요시간을 기록한다. 누락·변조 토큰, 블로그 삭제 후 새 발급 차단과 기발급 URL 유효성도 확인한다. 서명 URL은 결과에 저장하지 않는다. 페이지 조회 시 추가된 일괄 조회 시간은 이미지 GET 측정에서 제외된다.

## 이미지가 있는 페이지의 브라우저 측정

프론트 빌드 디렉터리(FRONTEND_DIST), Chrome 및 playwright-core 모듈(PLAYWRIGHT_CORE 경로 지정 가능)을 준비한다. V8 템플릿 사용 시 PowerShell에서 `$env:SUITE_USE_V8='1'` 설정 후 `.\load-tests\run-suite.ps1 -Mode PageMediaAB -Cycles 30`을 실행한다.

복제 DB에서 서로 다른 200×160 PNG를 1·5·20개씩 배치해 저장·발행한다. A는 서명 도입 전의 단일 Projection과 기존 이미지 경로를 사용하는 임시 컨트롤러, B는 현재 구현이다. 동일한 프론트 빌드와 Chrome에서 HTTP 캐시를 끄고 조건별로 4회씩 예열한 후 AB와 BA 순서를 교대한다. 이미지 요청 경로, 파일 바이트 합, 디코딩 및 조회수 증가를 검증한다. page-media.json의 visible은 탐색 시작부터 모든 이미지가 로드되고 보이는 상태에서 디코딩 완료 후 두 번째 애니메이션 프레임까지의 시간(ms)이다. fromApi는 페이지 API 요청 시작 기준이며 documentMs는 해당 API 응답 소요시간이다. 전체 표시 시간은 브라우저에서의 근사치이며 LCP와 구분한다.
