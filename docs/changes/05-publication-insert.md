# 05 · 최초 발행에서 같은 기본키를 왜 두 번 조회할까?

**적용** · [구현 커밋 ba62f25](https://github.com/arlen02-01/TheNounBlog/commit/ba62f256b3f65788e587b7fba49b07e468095bec) · [이슈 목록](README.md)

## 배경과 기존 구조

블로그와 게시글은 여러 발행본을 가질 수 있다. 지금 보여 줄 버전을 가리키는 포인터는 대상 ID를 기본키로 사용한다. 따라서 처음 만드는 포인터도 저장 전부터 ID가 있다.

| 단계 | 처리 흐름 |
| --- | --- |
| 기존 | `포인터 조회 → 없음 → ID가 있는 객체 생성 → save → merge 중 재조회 → INSERT` |
| 결정 | `포인터 조회 → 없음 → 신규 상태로 save → persist → INSERT` |

[변경 전 코드](https://github.com/arlen02-01/TheNounBlog/tree/8792fb4702635ca2090512e5e6e7295d57034bc8) · [구현 변경 내역](https://github.com/arlen02-01/TheNounBlog/commit/ba62f256b3f65788e587b7fba49b07e468095bec)

## 1. 문제 인식

서비스가 발행 포인터가 없음을 확인한 후에도 INSERT 직전에 같은 기본키로 SELECT가 한 번 더 실행됐다.

서비스에서 조회한 결과가 비어 있었다는 사실은 새 객체에 자동으로 전달되지 않는다. 이 매핑에서는 ID만 보면 이미 저장된 객체처럼 보이므로 Spring Data JPA가 merge 경로를 선택했다.

## 2. 가설 제시

상위 객체의 ID를 직접 지정하므로 Spring Data JPA가 신규 엔티티를 기존 객체로 판정해 merge 경로로 진입했을 가능성이 있다.

### 대안과 선택 근거

첫 행이 채택한 방식이다. 두 번째 행은 이해를 돕기 위한 사후 비교안이다. 실제 측정 범위는 아래 결과에 한정한다.

| 방안 | 판단 근거 |
| --- | --- |
| **Persistable로 객체의 신규 상태 전달** | 기존 save 호출을 유지하면서 새로 만든 경우에만 persist가 선택된다. 조회하거나 저장한 뒤에는 기존 객체로 취급한다. |
| 별도 INSERT 또는 네이티브 UPSERT | 한 문장으로 충돌까지 처리할 수 있으나 발행 포인터 변경 규칙과 영속성 컨텍스트 동기화를 별도로 관리해야 한다. |

필요한 정보는 이 인스턴스가 새로 만들어졌는지 여부 하나였다. @Transient는 DB 컬럼 매핑을 제외한다. 직렬화나 동시 요청 제어를 보장하지 않으며 기존 행을 새 객체로 재구성해 저장하면 기본키가 충돌할 수 있다.

## 3. 시도

`BlogPublication`과 `PostPublication`이 `Persistable`을 구현한다. `@Transient` 필드 `isNew`의 초기값은 `true`이며 `@PostLoad`와 `@PostPersist`에서 `false`가 된다. Spring Data JPA가 `save()` 안에서 이 값을 확인하므로 서비스에서 신규 여부를 다시 판단할 필요가 없다.

## 4. 결과

최초 발행 시 존재 확인 SELECT 2회가 1회로 줄었다. 이는 포인터 테이블에 대한 조회 수다. 전체 발행 요청의 모든 SQL이 한 건이라는 뜻은 아니다.

## 5. 검증

Plans에서 디자인과 게시글의 최초 발행 경로를 확인한다. 신규 포인터는 INSERT되고, 다시 발행한 뒤 공개 조회가 새 리비전을 읽는지 확인한다. @Transient는 JPA 매핑에서 제외한다는 의미다.

## 코드와 재현 자료

- [BlogPublication.java](../../modules/persistence/src/main/java/com/arlen/persistence/entity/BlogPublication.java)
- [PostPublication.java](../../modules/persistence/src/main/java/com/arlen/persistence/entity/PostPublication.java)
- [api-suite.cjs](../../load-tests/api-suite.cjs)
- [검증 절차](../testing.md) · Plans
