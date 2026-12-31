# 10 · 비어 있는 카테고리를 삭제할 때 왜 전체 게시글을 읽을까?

**적용** · [구현 커밋 e1951f2](https://github.com/arlen02-01/TheNounBlog/commit/e1951f29d2c0ef06676fd67a09b8b5862b366a6d) · [이슈 목록](README.md)

## 배경과 기존 구조

다른 글이나 하위 카테고리가 참조하는 카테고리는 삭제하면 안 된다. 카테고리 ID가 대상을 특정하므로 원래는 그 ID를 참조하는 행 하나만 찾았다.

| 단계 | 처리 흐름 (조건식 요약) |
| --- | --- |
| 기존 | `WHERE category_id = ? LIMIT 1` |
| 결정 | `WHERE blog_id = ? AND category_id = ? LIMIT 1` |

[변경 전 코드](https://github.com/arlen02-01/TheNounBlog/tree/16b707ef9082db8f0e002228b0a2390dd14d2777) · [구현 변경 내역](https://github.com/arlen02-01/TheNounBlog/commit/e1951f29d2c0ef06676fd67a09b8b5862b366a6d)

## 1. 문제 인식

카테고리 ID만으로 참조가 있는지 조회했다. 일치하는 행이 없으면 LIMIT 1을 써도 전체 게시글을 끝까지 검사했다.

첫 일치 행을 찾으면 끝내는 방식은 정작 정상 삭제가 가능한 빈 카테고리에서 가장 불리하다. 일치하는 행이 없다는 사실을 확인하려면 후보를 모두 읽어야 하기 때문이다.

## 2. 가설 제시

카테고리와 글이 같은 블로그에 속한다는 복합 외래 키를 활용하면 기존 인덱스로 탐색 범위를 제한할 수 있다.

### 대안과 선택 근거

첫 행이 채택한 방식이다. 두 번째 행은 이해를 돕기 위한 사후 비교안이다. 실제 측정 범위는 아래 결과에 한정한다.

| 방안 | 판단 근거 |
| --- | --- |
| **소유권을 확인한 블로그 ID로 범위 제한** | 기존 (blog_id, post_id) 인덱스에서 해당 블로그 구간을 찾은 뒤 카테고리 조건을 검사할 수 있다. |
| 카테고리 전용 인덱스 추가 | 큰 블로그에서도 후보를 더 줄일 수 있지만 글 추가와 분류 변경 때 유지할 인덱스가 늘어난다. |

두 조건은 같은 블로그 안에서만 참조가 성립한다는 전제를 사용한다. 논리 삭제한 글도 참조 검사에 남긴다. 한 블로그에 글이 집중되면 범위가 다시 커지므로 그때 복합 인덱스를 재검토한다.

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
