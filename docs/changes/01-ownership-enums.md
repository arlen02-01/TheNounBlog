# 01 · 소유권 검증을 합치면서 오류와 잠금을 유지할 수 있을까?

**추가 최적화 보류** · [구현 커밋 ec6e3d1](https://github.com/arlen02-01/TheNounBlog/commit/ec6e3d1306551feed8b760c00a8886661f1aa63f) · [이슈 목록](README.md)

## 1. 문제 인식

인증 사용자 확인과 소유권 비교가 여러 서비스에 흩어져 있었다. 검사 순서가 달라지면 같은 요청에 서로 다른 오류가 반환될 수 있었다.

## 2. 가설 제시

검사 순서는 한 곳에 두고, 블로그를 잠그는 시점만 호출자가 선택하면 권한 처리와 동시성 조건을 유지할 수 있다.

## 3. 시도

5개 서비스의 검사를 `BlogOwnershipValidator`로 모으고 일반 조회용 `requireOwnedBlog`와 변경용 `requireOwnedBlogForUpdate`를 구분했다. 사용자 상태와 블로그 생명주기를 enum으로 매핑했다. 이후 두 SELECT를 하나로 합칠 이점도 검토했다.

## 4. 결과

기존 4개 API의 실행계획에서 두 SELECT의 합은 0.168~0.224ms였다. 기본키로 각각 1행을 조회했다. 인증 실패, 블로그 없음, 타인 소유를 구분하고 잠금 흐름을 보존하기 위해 추가 통합은 보류했다.

## 5. 검증

Plans에서 목록·카테고리·통계의 사용자와 블로그 스캔을 확인한다. 변경 요청의 블로그 잠금도 확인한다. 이 수치는 DB 내부 시간이고 메서드 전체 시간이나 경합 대기시간은 측정하지 않았다.

## 코드와 재현 자료

- [BlogOwnershipValidator.java](../../apps/api-user/src/main/java/com/arlen/api_user/validation/BlogOwnershipValidator.java)
- [api-suite.cjs](../../load-tests/api-suite.cjs)
- [검증 절차](../testing.md) · Plans
