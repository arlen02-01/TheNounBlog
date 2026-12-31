# 02 · 게시글 추천에서 과거 조회수를 매번 더해야 할까?

**적용 · 강제 구체화 제외** · [구현 커밋 fe4af1d](https://github.com/arlen02-01/TheNounBlog/commit/fe4af1d431978ddf049643ca5d4386d80b8374ce) · [이슈 목록](README.md)

## 1. 문제 인식

전체 기간 인기 글을 뽑으려고 일별 통계 721,827행에 게시글과 공개 조건을 결합했다. 짧은 기간과 전체 기간의 처리량 차이가 컸다.

## 2. 가설 제시

게시글 단위로 먼저 합산하면 조인 입력이 줄고, 닫힌 날짜를 미리 집계하면 운영 기간이 늘어도 과거 원본을 매번 읽는 비용이 줄어들 것이다.

## 3. 시도

1. CTE에서 글별 조회수를 합산해 공개 조건과 결합할 행 수를 줄였다.
2. 상위 후보를 먼저 추리고 발행 리비전의 제목은 나중에 읽었다.
3. 과거 요약과 오늘 기록을 `UNION ALL`로 모아 다시 합산했다. 이 단계에서 일부 기간의 실행시간이 늘었다.
4. 두 입력 모두 글당 한 행이라는 점을 이용해 `FULL OUTER JOIN`으로 연결했다. 과거에만 읽힌 글과 오늘 처음 읽힌 글을 모두 보존했다.
5. V5에서 6일·29일 조회수가 양수인 행에 부분 인덱스를 두고, CTE를 강제로 구체화하는 대안도 비교했다.

## 4. 결과

첫 실험에서 전체 기간 조인 입력은 721,827행에서 25,835행으로 줄었다. 그러나 초기 사전집계안은 30일 SQL 중앙값이 132.25→186.88ms로 악화됐다. 계획에서 67행으로 예측한 구간이 실제 20,434행을 내보냈다. 사전집계 자체만으로 성능 개선이 보장되지 않았다.

## 5. 검증

동일 DB에서 예열 후 각 24회 교차 실행한 SQL 중앙값이다.

| 범위 | V5 | MATERIALIZED 실험 |
| --- | ---: | ---: |
| 7일 | 28.96 ms | 26.36 ms |
| 30일 | 41.58 ms | 46.23 ms |
| 전체 | 46.67 ms | 54.14 ms |

7일만 유리해 강제 구체화를 채택하지 않았다. 현재는 오늘만 직접 조회하고 그 외 기간은 집계 완료일을 확인한다. 집계가 지연되면 원본 합산으로 돌아간다. 초기 사전집계 실험과 이 비교는 데이터 준비 및 실행 시점이 달라 절대 시간을 이어서 비교하지 않는다.

## 코드와 재현 자료

- [PostViewAggregation.java](../../apps/api-user/src/main/java/com/arlen/api_user/recommendation/aggregation/PostViewAggregation.java)
- [RecommendationRepository.java](../../modules/persistence/src/main/java/com/arlen/persistence/repository/RecommendationRepository.java)
- [recommendation.js](../../load-tests/recommendation.js)
- [검증 절차](../testing.md) · 추천 기간별 실행계획 비교
