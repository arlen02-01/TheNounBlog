# 05 · 최초 발행에서 같은 기본키를 왜 두 번 조회할까?

**적용** · [구현 커밋 ba62f25](https://github.com/arlen02-01/TheNounBlog/commit/ba62f256b3f65788e587b7fba49b07e468095bec) · [이슈 목록](README.md)

## 1. 문제 인식

서비스가 발행 포인터가 없음을 확인한 후에도 INSERT 직전에 같은 기본키로 SELECT가 한 번 더 실행됐다.

## 2. 가설 제시

상위 객체의 ID를 직접 지정하므로 Spring Data JPA가 신규 엔티티를 기존 객체로 판정해 merge 경로로 진입했을 가능성이 있다.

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
