# 03 · 통합 검색의 페이지 번호에 전체 결과 건수가 필요할까?

**적용 · 응답 계약 변경** · [구현 커밋 805d207](https://github.com/arlen02-01/TheNounBlog/commit/805d207b898cd27b22407635aa4a345f4fc8ace3) · [이슈 목록](README.md)

## 1. 문제 인식

검색 한 번에 본문 외에 블로그와 게시글 COUNT가 각각 실행됐다. 화면은 현재 페이지 주변의 번호를 최대 5개만 표시한다.

## 2. 가설 제시

마지막으로 표시할 페이지의 첫 행이 존재하는지만 확인해도 필요한 번호와 다음 페이지 유무를 계산할 수 있다.

## 3. 시도

시작 페이지를 `max(0, page - 2)`로 정하고 최대 5개 번호의 끝을 판단할 만큼만 읽는다. 예를 들어 0페이지에서 크기 20이면 최대 81행을 읽는다. 81번째 행이 있으면 4페이지가 존재한다. 첫 20건만 응답하고 `startPage`, `endPage`, `hasNext`로 탐색 범위를 전달한다.

## 4. 결과

요청당 검색 SQL은 3건에서 1건으로 줄었다. Benchmark 전체 검색 첫 페이지에서 평균 HTTP 94.34→53.55ms, SQL 합 82.69→46.43ms였다. 초기 본문 쿼리 자체는 평균 45.89ms였다. 절감의 주된 원인은 두 COUNT 제거였다.

## 5. 검증

SearchAB에서 두 방식 각각 15초 예열, 초당 10회, 30초씩 ABBA 순서로 비교했다. 총 1,202건 성공, 미시작 0건이었다. 결과와 순서, 다음 페이지 유무를 대조했다. PublicSearchServiceTest 18건으로 빈 결과·끝 페이지·큰 페이지 번호도 확인한다.

## 코드와 재현 자료

- [PublicSearchService.java](../../apps/api-user/src/main/java/com/arlen/api_user/search/PublicSearchService.java)
- [PublicSearchServiceTest.java](../../apps/api-user/src/test/java/com/arlen/api_user/PublicSearchServiceTest.java)
- [search-ab.cjs](../../load-tests/search-ab.cjs)
- [검증 절차](../testing.md) · SearchAB
