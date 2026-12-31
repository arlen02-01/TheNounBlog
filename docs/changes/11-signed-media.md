# 11 · 이미지 하나마다 공개 문서를 다시 읽는 비용을 없앨 수 있을까?

**적용 · 5분 유효** · [구현 커밋 b5c0584](https://github.com/arlen02-01/TheNounBlog/commit/b5c058474da8057fb97bddb60176cc8b0d1a0332) · [이슈 목록](README.md)

## 1. 문제 인식

공개 이미지는 독립된 GET 요청이다. 참조 여부를 확인할 때마다 SELECT 4건과 디자인 JSON 변환이 반복됐다. URL을 직접 호출할 수 있어 페이지 조회가 끝났다는 이유만으로 검사를 생략할 수 없었다.

## 2. 가설 제시

발행 문서를 읽을 때 접근 가능한 이미지에 한해 짧은 유효기간의 URL을 발급하면 개별 파일 요청은 서명과 만료만 확인해도 된다.

## 3. 시도

MediaUrlProvider로 발급 방식을 분리했다. 같은 블로그의 미삭제 이미지 ID를 일괄 확인하고 5분간 유효한 서명 URL을 반환한다. 기존 이미지 경로와 편집자 세션 검증은 유지한다.

## 4. 결과

이미지당 SELECT가 4건에서 0건으로 줄었다. 이미지가 있는 페이지에는 파일 정보 조회가 1건 추가됐다.

| 브라우저 표시 평균 | 기존 | 서명 URL |
| --- | ---: | ---: |
| 1개 | 71.79 ms | 65.48 ms |
| 5개 | 76.45 ms | 71.46 ms |
| 20개 | 115.79 ms | 94.57 ms |

20개에서 페이지 API만 보면 9.77→12.11ms로 늘었다. 브라우저 전체 표시 p95는 127.70→99.80ms로 줄었다. **정책상 비용**도 있다. 이미 발급한 URL은 블로그 삭제나 비공개 전환 후에도 발급 시점부터 최대 5분간 유효하다. [키 관리와 접근 정책](../security.md)을 참고한다.

## 5. 검증

MediaUrlTest에서 299초와 300초 경계, 키 변경, 변조, 중복 ID를 검증했다. MediaAB에서 각 조건 100회, PageMediaAB에서 실제 Chrome과 1·5·20개 이미지로 총 180회 비교했다. 방식별 30회, 캐시 끔, 이미지당 약 94 KiB다. 네트워크와 동시 부하에 따라 결과가 달라진다.

## 코드와 재현 자료

- [PublicMediaUrls.java](../../apps/api-user/src/main/java/com/arlen/api_user/media/url/PublicMediaUrls.java)
- [MediaUrlTest.java](../../apps/api-user/src/test/java/com/arlen/api_user/media/url/MediaUrlTest.java)
- [media-ab.cjs](../../load-tests/media-ab.cjs)
- [page-media-ab.cjs](../../load-tests/page-media-ab.cjs)
- [검증 절차](../testing.md) · MediaAB · PageMediaAB
