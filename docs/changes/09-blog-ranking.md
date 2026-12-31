# 09 · 블로그 추천 조회에서 누적 기간의 영향을 줄일 수 있을까?

**적용** · [구현 커밋 16b707e](https://github.com/arlen02-01/TheNounBlog/commit/16b707ef9082db8f0e002228b0a2390dd14d2777) · [이슈 목록](README.md)

## 1. 문제 인식

7일 표본에서 일별 6,006행에 블로그와 공개 조건을 결합한 뒤 3,429개로 집계했다. 먼저 합산해도 전체 기간의 원본을 매번 읽어야 했다.

## 2. 가설 제시

어제까지의 조회수를 미리 계산해 두면 조회 기간이 길어져도 원본 합산량이 함께 늘어나는 현상을 줄일 수 있다.

## 3. 시도

V9에서 블로그 요약과 최근 29일의 반영 이력을 추가했다. BLOG_VIEW 상태는 게시글과 별도로 잠근다. 오늘 기록과 합칠 때 한쪽만 있는 블로그와 조회수 0인 기록을 보존한다.

## 4. 결과

블로그 5,475개, 일별 통계 480,429행에서 측정한 SQL 평균이다.

| 기간 | 직접 집계 | 사전집계 |
| --- | ---: | ---: |
| 7일 | 21.37 ms | 16.43 ms |
| 30일 | 34.97 ms | 20.57 ms |
| 전체 | 168.69 ms | 19.97 ms |

조회 기간에 따른 차이는 작아졌다. 블로그 수가 늘면 후보 결합과 정렬 비용은 증가할 수 있다.

## 5. 검증

BlogCheck에서 5,475개 블로그, 일별 480,429행으로 기준일을 고정해 방식별 1회 예열 후 4회씩 교차 측정했다. 오늘을 포함한 네 기간의 순위·합계가 일치했다. 집계 지연과 이력 손상을 주입하고 재시작 후 이틀치 복구를 대조했다. 다중 서버와 월간 예약 실행은 미검증이다.

## 코드와 재현 자료

- [BlogViewAggregation.java](../../apps/api-user/src/main/java/com/arlen/api_user/recommendation/aggregation/BlogViewAggregation.java)
- [RecommendationRepository.java](../../modules/persistence/src/main/java/com/arlen/persistence/repository/RecommendationRepository.java)
- [blog-check.cjs](../../load-tests/blog-check.cjs)
- [검증 절차](../testing.md) · BlogCheck
