# 07 · 방문자가 발행 글을 읽을 때 초안도 가져와야 할까?

**적용** · [구현 커밋 1a4afac](https://github.com/arlen02-01/TheNounBlog/commit/1a4afac010c4470f0c300277b0b1e8177b557505) · [이슈 목록](README.md)

## 1. 문제 인식

공개 상세 요청은 블로그·게시글·발행 포인터·리비전·조회수 순으로 SELECT 5건을 실행했다. 게시글 상태를 확인하면서 초안까지 읽고 발행 본문을 다시 읽었다.

## 2. 가설 제시

발행 정보와 본문을 한 번에 조회하면 첫 네 번의 왕복과 초안 전송을 줄일 수 있다. 블로그와 글을 구별하는 두 오류는 그대로 유지해야 한다.

## 3. 시도

블로그를 기준으로 발행 가능한 게시글과 현재 리비전을 LEFT JOIN했다. 글의 공개 조건은 ON에 두고 같은 글의 리비전인지 확인했다. 조회수 합산은 별도로 유지했다.

## 4. 결과

SELECT가 5회에서 2회로 줄었다. 블로그·게시글 조회수 기록은 두 건 모두 유지했다.

| 초안 크기 | 기존 HTTP 평균 | 변경 HTTP 평균 |
| --- | ---: | ---: |
| 1 KiB | 26.50 ms | 17.70 ms |
| 10 KiB | 23.49 ms | 16.22 ms |
| 100 KiB | 27.44 ms | 15.36 ms |

방문자에게 반환한 발행 본문은 약 1 KiB로 고정했다.

## 5. 검증

PostDetailAB에서 측정한 1,208건이 모두 성공했다. 비공개·삭제·미존재 블로그, 삭제·미발행·미존재 글, 발행 포인터 누락과 조회수 증가를 확인했다. JOIN과 컬럼 축소의 기여도는 별도로 측정하지 않았다.

## 코드와 재현 자료

- [PostService.java](../../apps/api-user/src/main/java/com/arlen/api_user/post/PostService.java)
- [PostRepository.java](../../modules/persistence/src/main/java/com/arlen/persistence/repository/PostRepository.java)
- [post-detail-ab.cjs](../../load-tests/post-detail-ab.cjs)
- [검증 절차](../testing.md) · PostDetailAB
