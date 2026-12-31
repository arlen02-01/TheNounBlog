# 06 · 목록 조회 시간이 초안 본문 크기에 따라 달라지는 이유

**적용** · [구현 커밋 eb8a6d8](https://github.com/arlen02-01/TheNounBlog/commit/eb8a6d80aac7a5443ce437a42309d7568a28eb45) · [이슈 목록](README.md)

## 1. 문제 인식

목록 응답에는 게시글 ID, 제목, 경로, 발행일, 상태만 들어가지만 서비스가 Post 엔티티 전체를 읽었다. 응답을 만들 때 초안을 버려도 이미 DB에서 초안 JSON을 가져온 뒤였다.

## 2. 가설 제시

조회 컬럼을 응답에 사용하는 5개로 한정하면 초안이 커져도 목록 요청당 읽는 양이 거의 일정할 것이다.

## 3. 시도

PostRepository.findPostsForManagement가 ManagementPostSummary를 반환하도록 바꿨다. 블로그 범위, 삭제 여부, 상태와 검색어 필터, 수정일·ID 정렬 및 전체 건수는 유지했다.

## 4. 결과

51건 중 첫 20건을 조회한 평균 HTTP 시간이다.

| 글당 초안 크기 | 엔티티 조회 | Projection |
| --- | ---: | ---: |
| 1 KiB | 15.75 ms | 13.72 ms |
| 10 KiB | 21.64 ms | 12.18 ms |
| 100 KiB | 72.41 ms | 11.56 ms |

초안이 클수록 차이가 컸다. 변경 후 더 큰 본문에서 시간이 짧아진 차이까지 본문 크기의 영향으로 단정할 수는 없다.

## 5. 검증

PostListAB로 1,206건을 측정했다. 기본 목록, 초안, 발행, 대소문자 혼합 검색, 빈 결과와 마지막 페이지 응답을 비교했다. 본문 크기 순서를 고정해 JVM 예열 영향이 남을 수 있다.

## 코드와 재현 자료

- [PostRepository.java](../../modules/persistence/src/main/java/com/arlen/persistence/repository/PostRepository.java)
- [post-list-ab.cjs](../../load-tests/post-list-ab.cjs)
- [검증 절차](../testing.md) · PostListAB
