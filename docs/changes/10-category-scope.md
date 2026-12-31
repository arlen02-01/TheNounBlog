# 10 · 비어 있는 카테고리를 삭제할 때 왜 전체 게시글을 읽을까?

**적용** · [구현 커밋 e1951f2](https://github.com/arlen02-01/TheNounBlog/commit/e1951f29d2c0ef06676fd67a09b8b5862b366a6d) · [이슈 목록](README.md)

## 1. 문제 인식

카테고리 ID만으로 참조가 있는지 조회했다. 일치하는 행이 없으면 LIMIT 1을 써도 전체 게시글을 끝까지 검사했다.

## 2. 가설 제시

카테고리와 글이 같은 블로그에 속한다는 복합 외래 키를 활용하면 기존 인덱스로 탐색 범위를 제한할 수 있다.

## 3. 시도

게시글과 하위 카테고리 존재 검사에 blogId를 추가했다. 게시글 인덱스 (blog_id, post_id)의 첫 컬럼으로 후보를 줄인다. 새 인덱스는 추가하지 않았다.

```sql
SELECT post_id
FROM posts
WHERE blog_id = :blogId AND post_category_id = :categoryId
LIMIT 1;
```

논리 삭제된 글도 해당 카테고리를 참조할 수 있으므로 `deleted_at`으로 제외하지 않는다.

## 4. 결과

참조가 없는 표본에서 게시글 검사 대상이 32,850행에서 41행으로 줄었다. 참조 확인 SQL은 평균 2.212→0.063ms였다. 삭제 요청 전체가 같은 비율로 빨라졌다고 해석하지 않는다.

## 5. 검증

동일 DB에서 예열 후 기존·변경 각 20회 실행했다. Plans에서 하위 카테고리·활성 글·논리 삭제 글 참조 시 409, 없는 카테고리 404, 정상 삭제 204를 확인했다. 하위 카테고리는 표본이 1행이라 순차 스캔이었다.

## 코드와 재현 자료

- [CategoryService.java](../../apps/api-user/src/main/java/com/arlen/api_user/category/CategoryService.java)
- [PostRepository.java](../../modules/persistence/src/main/java/com/arlen/persistence/repository/PostRepository.java)
- [api-suite.cjs](../../load-tests/api-suite.cjs)
- [검증 절차](../testing.md) · Plans
