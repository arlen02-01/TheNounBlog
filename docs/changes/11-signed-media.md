# 공개 이미지 URL 발급과 파일 조회 분리

기준 브랜치 `perf/10-category-scope` → `feat/11-signed-media`

## 배경과 변경

공개 문서의 IMAGE 블록에서 참조하는 같은 블로그의 미삭제 파일만 일괄 조회한다. MediaUrlProvider를 두고 로컬 구현이 5분 서명 URL을 발급한다. 기존 이미지 경로도 유지한다.

## 검증과 판단

발급 후 삭제·비공개로 바꿔도 기존 URL은 최대 5분간 유효하다. 미디어 요청당 SELECT 4→0회, 이미지 포함 문서 조회 시 일괄 SELECT 1회가 추가된다. 운영 환경은 MEDIA_SIGNING_KEY를 인스턴스 간 공유한다.
