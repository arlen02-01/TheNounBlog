# 12 · 기간 통계에도 추천용 사전집계를 적용해야 할까?

**직접 집계 유지** · [구현 커밋 ae7a7f8](https://github.com/arlen02-01/TheNounBlog/commit/ae7a7f87297782fe889c8b2e7cb5806af566cb94) · [이슈 목록](README.md)

## 1. 문제 인식

추천은 서비스 전체를 대상으로 하지만 관리 통계는 특정 블로그에 한정된다. 추천 요약은 사용자가 임의로 지정하는 기간을 모두 표현하지 못한다.

## 2. 가설 제시

블로그와 날짜 조건을 먼저 적용하면 보통 규모에서는 원본 조회 비용이 낮을 것이다. 글 수와 기간이 동시에 커지면 이 가정이 깨질 수 있다.

## 3. 시도

복제 DB에서 한 블로그에 100개와 1,000개의 글을 두고 글마다 1,095일간 매일 통계를 생성했다. 30일·365일·1,095일을 번갈아 조회했다.

## 4. 결과

한 블로그의 게시글별 통계 평균 HTTP 응답시간이다.

| 글 수 | 30일 | 365일 | 1,095일 |
| --- | ---: | ---: | ---: |
| 100개 | 17.28 ms | 25.41 ms | 49.67 ms |
| 1,000개 | 33.17 ms | 152.42 ms | 443.62 ms |

1,000개·3년의 p95는 539.41ms였다. 별도 블로그 개요 조회는 3년 평균 17.18ms였다. 현재는 직접 집계를 유지한다.

## 5. 검증

StatsCheck에서 9개 조건을 5회씩 예열하고 30회씩 총 270건의 합계와 동점 순서를 대조했다. 별도 EXPLAIN에서 1,000개·1년 이상은 병렬 순차 스캔이었다. 실제 대형 블로그의 장기 조회 비중과 허용 지연시간을 파악한 뒤 재검토한다.

## 코드와 재현 자료

- [ViewService.java](../../apps/api-user/src/main/java/com/arlen/api_user/statistics/ViewService.java)
- [PostDailyStatRepository.java](../../modules/persistence/src/main/java/com/arlen/persistence/repository/PostDailyStatRepository.java)
- [stats-check.cjs](../../load-tests/stats-check.cjs)
- [검증 절차](../testing.md) · StatsCheck
