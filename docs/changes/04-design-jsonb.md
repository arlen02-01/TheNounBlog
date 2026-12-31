# 04 · 블록별 검증을 유지하면서 한 페이지를 한 번에 저장할 수 있을까?

**적용 · 이관 검증** · [구현 커밋 8792fb4](https://github.com/arlen02-01/TheNounBlog/commit/8792fb4702635ca2090512e5e6e7295d57034bc8) · [이슈 목록](README.md)

## 1. 문제 인식

블록 속성과 부모 관계를 관리하기 위해 개별 블록을 행으로 저장했다. 편집기는 한 페이지를 통째로 전송해 블록 수에 따라 저장 SQL이 늘었다.

## 2. 가설 제시

검증 단위와 저장 단위를 나누면 개별 요소의 유효성을 검사하면서도 문서 단위로 저장할 수 있다.

## 3. 시도

V6에서 한 문서의 블록 배열을 JSONB로 옮겼다. 부모는 문서 내부 키로 연결하고 중복·순환과 외부 참조를 검사한다. V7은 블록 정의와 버전을 관리한다. V8에서 이전 테이블을 제거했다.

## 4. 결과

초안 저장 구조만 바꾼 시점의 평균 HTTP 시간이다.

| 작업 | V5 | V6 |
| --- | ---: | ---: |
| 300블록 신규 저장 | 395.16 ms | 24.33 ms |
| 50블록 트리 저장 | 118.39 ms | 18.23 ms |
| 300블록 조회 | 16.82 ms | 17.82 ms |
| 이미지 포함 50블록 변경 없이 저장 | 19.55 ms | 19.94 ms |

큰 문서를 새로 저장할 때 효과가 가장 컸다. 조회와 변경 없는 저장에서는 단축을 확인하지 못했다. V7 이후 정의 검증까지 포함한 측정과는 구분한다.

## 5. 검증

복제본을 V5·V6·V6·V5 순으로 실행해 조건별 15회씩, 버전당 30회 측정했다. 각 실행은 별도 JVM이었다. 복원본에서 부모 키·속성·미디어·발행본을 대조했다. DraftPlans에서 정의 조회를 포함한 저장 SQL, DraftMeasure에서 저장 후 재조회 결과를 확인할 수 있다. 현재 스크립트만으로 과거 버전 속도가 재현되지는 않는다.

## 코드와 재현 자료

- [BlockDefinitionValidator.java](../../apps/api-user/src/main/java/com/arlen/api_user/blog/BlockDefinitionValidator.java)
- [BlogService.java](../../apps/api-user/src/main/java/com/arlen/api_user/blog/BlogService.java)
- [draft-cases.cjs](../../load-tests/draft-cases.cjs)
- [draft-migration.cjs](../../load-tests/draft-migration.cjs)
- [검증 절차](../testing.md) · DraftPlans · DraftMeasure · MigrationCheck
