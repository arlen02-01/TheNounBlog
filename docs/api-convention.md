
# API 오류 응답

사용자 API는 `modules:web-error`에 의존하고 `@Import(GlobalExceptionHandler.class)`로 공용 핸들러를 등록한다.

핸들러가 처리하는 오류는 `application/problem+json`으로 반환한다. 응답의 `status`는 HTTP 상태, `detail`은 사용자에게 보여줄 기본 메시지, `code`는 클라이언트가 분기하는 안정적인 코드다.

| 코드 | HTTP 상태 | 조건 |
| --- | --- | --- |
| `INVALID_REQUEST_BODY` | 400 | 본문을 읽을 수 없음 |
| `VALIDATION_FAILED` | 400 | 입력 검증 실패 |
| `DUPLICATE_EMAIL` | 409 | 회원가입 이메일 중복 |

오류 코드는 사용 서버 수와 관계없이 `modules:web-error`에서 관리한다. 공통 요청 오류는 `CommonErrorCode`에 두고, 인증 오류처럼 기능에 속하는 코드는 `AuthErrorCode` 등 기능별 타입으로 정의한다. 각 앱은 해당 코드를 `ApiException`에 담아 전달한다.

## 공개 검색

`GET /search`는 비로그인 요청을 허용한다. `q`는 공백을 제거한 뒤 필수이고, `type`은 ALL(기본값), BLOG, POST를 지원한다. `page`는 0 이상(기본값 0), `size`는 1~100(기본값 20)이다. 잘못된 입력은 400이다. v0.5의 TOPIC 범위는 후속으로 연기했다.

성공 응답은 200과 `items`, `page`, `size`, `startPage`, `endPage`, `hasNext`를 반환한다. 각 결과는 `type`, `id`, `title`, `url`을 포함한다. 공개·활성·미삭제 상태이며 검색 노출을 허용한 블로그의 이름과 공개·미삭제·발행 게시글의 현재 발행 리비전 제목을 부분 검색한다. ALL은 합친 결과에서 제목, 유형 및 ID 오름차순으로 정렬하고 페이징한다. 전체 건수와 전체 페이지 수는 제공하지 않는다. 기존 클라이언트는 함께 갱신한다.

페이지 번호는 0부터 시작한다. 결과가 있으면 `startPage`는 max(0, page - 2), `endPage`는 시작부터 최대 5개 범위에 실제로 존재하는 마지막 페이지(포함)다. `hasNext`는 현재 페이지 바로 다음에 결과가 있는지 나타낸다. 빈 검색 결과와 범위를 벗어난 요청은 요청한 page와 size를 유지하고 items는 빈 배열, startPage는 0, endPage는 -1, hasNext는 false로 반환한다.


## 관리용 블로그 상세와 기본 정보 수정

`GET /blogs/{blogId}`는 소유자의 로그인 세션으로 호출한다. 요청 본문과 쿼리 파라미터는 없다. 성공 응답은 200이며 `blogId`, `name`, `description`, `subdomain`, `visibility`를 반환한다.

`PATCH /blogs/{blogId}`는 소유자의 로그인 세션과 CSRF 토큰으로 호출한다. 현재 구현은 기본 정보 폼 전체를 저장한다. `name`은 공백만 입력할 수 없고 최대 120자이며, `visibility`는 필수이며 `PUBLIC` 또는 `PRIVATE`다. 프론트는 기존 값을 포함해 세 필드를 모두 보낸다. `description`은 공백을 허용하고 `null` 또는 생략하면 기존 소개를 비운다. 성공 응답은 200과 상세 조회와 같은 구조다.

서브도메인은 읽기 전용이며 요청 DTO에 포함되지 않는다. v0.5에 정의된 개별 필드 PATCH와 요청 내 `subdomain`에 대한 명시적 거부는 현재 구현과 차이가 있다. 검색 노출 설정은 별도 설정 API의 범위다.

두 API는 미인증 또는 비활성 계정에 401, 다른 소유자에게 403, 없거나 삭제된 블로그에 404를 반환한다. 수정 입력의 검증 실패는 400이다.


## 블로그 논리 삭제

`DELETE /blogs/{blogId}`는 로그인한 소유자의 세션과 CSRF 토큰을 요구한다. 요청 본문 없이 호출하며 성공 시 204를 반환한다. 블로그 행을 잠가 `deletedAt`을 기록한다. 삭제 후 목록과 무료 슬롯 사용량에서 제외되며 공개 페이지·게시글과 기존 경로의 이미지 조회 및 새 서명 URL 발급을 차단한다. 삭제 전 발급한 이미지 URL은 만료까지 최대 5분 동안 사용할 수 있다. 주소는 계속 점유한다. 타인 소유는 403, 없거나 이미 삭제된 블로그는 404다.


## 검색·SEO·시간대 설정

`GET /blogs/{blogId}/settings`는 로그인한 소유자에게 `allowSearchIndexing`, `seoTitle`, `seoDescription`, `timezone`을 반환한다. `PATCH`는 같은 경로에서 소유자 세션과 CSRF 토큰으로 설정 폼 전체를 받아 저장하고, 조회와 같은 응답을 200으로 반환한다.

`allowSearchIndexing`과 `timezone`은 필수다. SEO 제목과 설명은 각각 최대 180자와 300자이며 null이면 비운다. 시간대는 최대 40자이고 Java 시간대 ID로 해석 가능해야 한다. 해석할 수 없는 시간대는 `400 INVALID_TIMEZONE`, 설정 행이 없으면 `404 BLOG_SETTINGS_NOT_FOUND`를 반환한다.


## 디자인 발행

`POST /blogs/{blogId}/design/publish`는 블로그 소유자의 로그인 세션과 CSRF 헤더가 필요하다. 요청의 `releaseNote`는 새 릴리스에만 기록한다. 성공 시 201과 `releaseId`, `releaseNumber`, `publishedAt`, `publicUrl`을 반환한다. 기존 응답에서 `publicUrl` 값은 블로그의 서브도메인이다.

같은 디자인 버전으로 다시 요청하면 기존 릴리스와 최초 발행 시각을 반환한다. 메모만 바꿔도 기존 메모를 덮어쓰지 않는다. 다른 릴리스가 공개 중이면 해당 디자인 버전의 릴리스를 다시 연결한다. 요청 사이에 작업본 저장이 성공하면 최신 버전으로 발행한다.

## 디자인 문서 목록

`GET /blogs/{blogId}/documents`는 로그인한 블로그 소유자에게 미삭제 페이지와 모달을 반환한다. 선택 쿼리 `type`은 `PAGE` 또는 `MODAL`이다. 생략하면 전체를 조회한다. 200 응답은 `documentId`, `blogId`, `type`, `title`, `slug`, `isHome`, `draftVersion`이 포함된 배열이다. 홈을 먼저, 나머지를 문서 ID 오름차순으로 정렬한다. 작업본이 없는 문서의 `draftVersion`은 null이다.


## 디자인 문서 생성

`POST /blogs/{blogId}/documents`는 소유자 세션과 CSRF 토큰을 요구한다. `type`과 `title`은 필수다. `PAGE`는 소문자·숫자·하이픈 형식의 `slug`가 필요하며 home은 예약된다. `MODAL`은 `slug`를 생략하거나 null을 보낸다. 타입별 경로 규칙 위반은 422, 같은 블로그의 미삭제 페이지 경로 중복은 409다.

문서와 초기 작업본을 한 트랜잭션으로 저장하고 `isHome=false`, `draftVersion=1`을 포함한 문서 객체를 201로 반환한다.


## 디자인 문서 수정

`PATCH /blogs/{blogId}/documents/{documentId}`는 소유자 세션과 CSRF 토큰을 요구한다. 화면은 기존 값을 포함해 `title`과 `slug`를 함께 보낸다. 제목은 공백만 입력할 수 없고 최대 150자다. 일반 페이지 주소는 필수이며 최대 120자, 생성과 동일한 형식과 예약어 제한을 적용한다. 새 주소가 이미 사용 중이면 409다. 홈과 모달은 기존 주소를 보내야 하며, 변경을 요청하면 422다.

성공 시 200과 문서 객체를 반환한다. 기존 작업본 버전은 유지된다. 변경한 공개 페이지 주소는 디자인 재발행 후 적용된다. v0.5의 부분 수정 및 홈 지정에 비해 전체 폼 저장과 기존 홈 유지로 범위를 제한한다.


## 디자인 문서 논리 삭제

`DELETE /blogs/{blogId}/documents/{documentId}`는 소유자의 로그인 세션과 CSRF 토큰을 요구한다. 요청 본문 없이 호출하며 성공 시 204를 반환한다. 홈 페이지는 422 `HOME_DOCUMENT_DELETE_NOT_ALLOWED`다. 같은 블로그의 다른 미삭제 문서가 작업본에서 OPEN_MODAL 또는 NAVIGATE로 대상 문서를 참조하면 409 `DESIGN_DOCUMENT_IN_USE`다.

삭제와 작업본 저장은 같은 블로그 행 잠금을 사용한다. 삭제된 문서는 관리 목록에서 제외되고, 공개본에서는 다음 디자인 발행 때 제외된다. 주소 문자열로 저장된 링크는 별도로 정리한다.


## 게시글 생성

`POST /blogs/{blogId}/posts`는 블로그 소유자의 로그인 세션과 CSRF 토큰으로 호출한다. 요청의 `title`, `slug`, `body`는 필수다. `summary`는 최대 500자의 선택 필드이며, `categoryId`를 지정하면 해당 블로그 소속이어야 한다. 성공 응답은 201과 `postId`, `draftVersion`, `postStatus`다. 초기 버전은 1이며 상태는 DRAFT다.

중복 주소는 `409 DUPLICATE_POST_SLUG`, 사용할 수 없는 카테고리는 `422 INVALID_POST_CATEGORY`를 반환한다. v0.5에서 요청 필드 `summary`를 확장했다.

## 게시글 작업본 조회

`GET /blogs/{blogId}/posts/{postId}`는 블로그 소유자의 로그인 세션으로 호출한다. 성공 응답은 200이며 현재 작업본의 `postId`, `blogId`, `slug`, `title`, `summary`, `categoryId`, `body`, `draftVersion`, `postStatus`, `publishedAt`을 반환한다. `summary`는 초안 생성 계약에 맞춰 조회 응답에도 포함한다.

타인 소유 블로그는 `403 BLOG_ACCESS_DENIED`다. 대상 블로그에 속한 미삭제 게시글이 없으면 `404 POST_NOT_FOUND`를 반환한다.

## 게시글 작업본 수정

`PUT /blogs/{blogId}/posts/{postId}`는 블로그 소유자의 로그인 세션과 CSRF 토큰으로 호출한다. `baseVersion`, `title`, `slug`, `body`는 필수다. `summary`와 `categoryId`는 선택이며 생략하면 해당 값을 비운다. v0.5 수정 요청에 필수 `slug`와 선택 `summary`를 추가했다.

작업본의 버전이 요청 값과 일치하면 수정하고 버전을 1 증가시킨다. 응답은 200과 `postId`, `draftVersion`, `postStatus`다. 공개 리비전과 공개 포인터는 유지한다. 발행된 글은 기존 주소를 보내야 한다.

오래된 버전은 `409 POST_DRAFT_VERSION_CONFLICT`, 발행 후 주소 변경은 `409 POST_SLUG_LOCKED`, 중복 주소는 `409 DUPLICATE_POST_SLUG`다.

## 게시글 발행

`POST /blogs/{blogId}/posts/{postId}/publish`는 블로그 소유자의 로그인 세션과 CSRF 토큰으로 호출한다. 요청 본문 없이 저장된 작업본을 발행한다. 잠금 획득 시점의 작업본 버전으로 만든 리비전이 있으면 재사용하고 그 리비전을 공개한다. 재시도 전에 작업본이 변경됐다면 최신 작업본이 발행된다. 성공 시 200과 `postId`, `postStatus` (`PUBLISHED`), `publishedAt`을 반환한다.

게시글 행을 잠근 뒤 해당 버전의 리비전이 없을 때만 생성한다. 공개 포인터와 발행 상태는 같은 트랜잭션에서 처리한다. 재발행 시 이전 리비전을 보존하며 작업본 버전은 그대로 유지한다.

## 공개 모달 조회

`GET /public/blogs/{subdomain}/modals/{documentId}`는 비로그인 방문자가 호출한다. 공개·활성·미삭제 블로그의 현재 디자인 발행본에서 요청 ID의 MODAL 스냅샷을 찾으면 200과 공개 페이지와 같은 JSON 구조를 반환한다. `type`은 MODAL이며 `title`은 null이다. PAGE ID, 현재 발행본에 없는 모달 또는 공개할 수 없는 블로그는 404다.


공개 페이지와 모달의 응답에 `mediaUrls`를 포함한다. 키는 문자열로 표현한 미디어 ID이고 값은 GET에 사용할 서명 URL이다. 현재 발행 문서에서 IMAGE로 참조한 같은 블로그 소속의 미삭제 이미지만 포함한다. 같은 ID는 한 번만 발급한다. 대상이 없으면 빈 객체를 반환한다. URL을 DB나 발행 JSON에 저장하지 않는다.

로컬 구현에서는 `GET /public/blogs/media/content?token=…`으로 조회한다. 세션 없이 유효한 서명으로 5분간 파일을 읽을 수 있다. 성공 시 200과 파일, Content-Type, Content-Length, Cache-Control: no-store를 반환한다. 토큰 누락·변조·만료 또는 파일 부재 시 404 MEDIA_NOT_FOUND다. 클라이언트는 URL을 직접 조립하지 않고 응답 값을 그대로 사용한다.

기존 페이지·모달 이미지 경로는 호환을 위해 유지한다. 기존 공개 모달의 IMAGE 블록은 `GET /public/blogs/{subdomain}/modals/{documentId}/media/{assetId}/content`로 표시한다. 비로그인 요청을 허용하며 현재 발행본의 해당 모달이 참조하는 같은 블로그의 미삭제 이미지에만 200, 이미지 바이너리, Content-Type과 Content-Length를 반환한다. 참조하지 않는 이미지는 404다.

## 공개 게시글 상세

`GET /public/blogs/{subdomain}/posts/{slug}`는 비로그인 조회를 허용한다. 운영 중인 공개 블로그의 미삭제 공개 게시글에 현재 발행 리비전이 있으면 200과 `postId`, `title`, `slug`, `body`, `publishedAt`을 반환한다. 제목과 본문은 공개 포인터가 가리키는 리비전에서 읽는다. 공개할 수 있는 글이 없으면 404를 반환한다.

게시글 응답의 `publishedAt`은 최초 공개 시각이다. 최초 발행 시 설정하고 재발행에서도 유지한다.

## 공개 게시글 목록

`GET /public/blogs/{subdomain}/posts`는 비로그인 조회를 허용한다. 쿼리의 `page`는 0 이상이고 기본값은 0이다. `size`는 1~100이며 기본값은 20이다. 범위 오류는 400, 공개 상태이고 운영 중인 블로그를 찾을 수 없으면 404를 반환한다.

성공 시 200과 `items`, `page`, `size`, `totalElements`, `totalPages`를 반환한다. 항목은 `postId`, `title`, `slug`, `publishedAt`을 포함한다. 제목은 현재 공개 리비전, 시각은 최초 공개 시각이다. 첫 공개 시각 내림차순으로 정렬하고 동률은 게시글 ID 내림차순으로 정렬한다. 공개 글이 없으면 빈 목록을 반환한다.

## 관리용 게시글 목록

`GET /blogs/{blogId}/posts`는 로그인한 소유자가 호출한다. `status`는 ALL(기본값), DRAFT, PUBLISHED 중 하나이며, `q`는 선택 제목 부분 검색어다. 공백 검색어는 생략한 것으로 처리한다. `page`는 0 이상(기본값 0), `size`는 1~100(기본값 20)이다.

성공 시 200과 `items`, `page`, `size`, `totalElements`, `totalPages`를 반환한다. 목록 항목은 `postId`, `title`, `slug`, `publishedAt`, `postStatus`를 담는다. v0.5의 목록 항목에서 본문을 제외했으며, 본문은 작업본 상세 조회에서 가져온다. 제목은 현재 작업본 제목이다. 삭제되지 않은 글을 수정 시각 내림차순, 동률이면 게시글 ID 내림차순으로 정렬한다.

## 카테고리 관리

`GET /blogs/{blogId}/categories`는 소유자의 카테고리 목록을 `sortOrder`, `categoryId` 오름차순으로 반환한다. `POST /blogs/{blogId}/categories`는 `name`과 선택 항목 `sortOrder`(기본값 0), `parentCategoryId`를 받아 생성하고 201을 반환한다.

`PUT /blogs/{blogId}/categories/{categoryId}`는 이름, 표시 순서, 부모를 한 번에 저장하고 200을 반환한다. 이름과 표시 순서는 필수다. 부모가 `null`이면 최상위다. v0.5의 PATCH에서 PUT으로 변경했다. 변경할 부모가 같은 블로그에 존재하지 않거나 순환을 만들면 `422 INVALID_PARENT_CATEGORY`를 반환한다. 수정 시 블로그 행 잠금으로 동시에 계층이 변경되는 요청을 직렬화한다.

생성·수정·조회 응답 항목은 `categoryId`, `blogId`, `name`, `sortOrder`, `parentCategoryId`를 포함한다. 생성과 수정에는 로그인 세션과 CSRF가 필요하다.

`DELETE /blogs/{blogId}/categories/{categoryId}`는 소유자의 로그인 세션과 CSRF 토큰이 필요하다. 하위 카테고리와 참조 게시글이 없는 카테고리를 물리 삭제하고 204를 반환한다. 논리 삭제된 게시글의 참조도 포함한다. 참조가 있거나 삭제 시 해당 외래 키에 걸리면 `409 CATEGORY_IN_USE`, 대상 블로그에 카테고리가 없으면 `404 CATEGORY_NOT_FOUND`를 반환한다.

## 블록 정의와 초안 호환성 (V7)

로그인한 사용자가 `GET /block-definitions`를 호출하면 200과 활성 정의 배열을 반환한다. 미인증은 401이다. 요청 파라미터는 없으며 sortOrder, code 순서다. 항목은 code, version, rendererType, name, description, category, icon, sortOrder, allowChildren, defaultLayout, defaultProps, propsSchema를 제공한다.

편집기는 정의의 기본값을 복사하고 각 블록에 definitionCode, definitionVersion과 기존 렌더러 type을 저장한다. 두 필드를 모두 생략한 구형 요청은 type과 동일한 코드의 버전 1로 처리한다. 한쪽 누락, 미등록 조합 및 렌더러 불일치는 422 INVALID_BLOCK_DEFINITION이다. 비활성 버전의 신규 배치는 INACTIVE_BLOCK_DEFINITION, 허용하지 않은 자식 배치는 BLOCK_CHILDREN_NOT_ALLOWED, 잘못된 속성은 INVALID_BLOCK_PROPS로 422를 반환한다.

기존 문서에서 같은 키·렌더러·정의 버전인 비활성 블록은 계속 편집할 수 있다. 이전 규칙으로 저장된 속성이 새 검증에 맞지 않으면 기존 props 전체가 그대로인 경우에 한해 유지된다. 이미 있던 부모 관계도 같은 부모 키와 정의인 경우 보존한다. 새 배치에는 이 예외가 적용되지 않는다. 발행본은 당시의 속성을 보존하며 최신 기본값으로 덮어쓰지 않는다.
