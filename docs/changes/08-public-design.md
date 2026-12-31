# 08 · 페이지와 모달은 왜 한 문서를 읽을 때 네 번 조회할까?

**적용** · [구현 커밋 bd2e6f0](https://github.com/arlen02-01/TheNounBlog/commit/bd2e6f0f4335249d433eaab16ec0f2bd6401f7d3) · [이슈 목록](README.md)

## 1. 문제 인식

공개 디자인은 블로그와 현재 발행 포인터, 릴리스, 스냅샷을 순서대로 읽었다. JSON은 마지막 단계에서 한 번만 가져오므로 초안 중복 전송 사례와 원인이 달랐다.

## 2. 가설 제시

발행 관계를 한 쿼리로 연결하면 문서 본문을 그대로 반환하면서 DB 왕복을 줄일 수 있다.

## 3. 시도

홈은 isHome, 일반 페이지는 경로, 모달은 문서 ID로 찾는다. 공개 블로그와 같은 블로그의 발행본만 연결하고 각 경로가 같은 응답 변환 함수를 쓴다.

## 4. 결과

서명 URL 도입 전 디자인 SELECT가 4회에서 1회로 줄었다.

| 문서 | 기존 HTTP 평균 | 변경 HTTP 평균 |
| --- | ---: | ---: |
| 페이지 50블록 | 11.62 ms | 6.98 ms |
| 페이지 300블록 | 12.55 ms | 8.07 ms |
| 모달 3블록 | 7.15 ms | 3.14 ms |

현재 이미지가 있는 문서에는 [파일 정보 일괄 조회](11-signed-media.md) 한 건이 추가된다.

## 5. 검증

DesignAB의 완료된 재실행에서 총 1,208건 성공. 일반 경로·홈·모달 응답, 잘못된 문서 유형과 미발행 오류, 페이지 방문 수 증가와 모달 미증가를 대조했다. 도중 DB 확인 명령이 실패한 실험은 제외했다.

## 코드와 재현 자료

- [DesignReleaseDocumentRepository.java](../../modules/persistence/src/main/java/com/arlen/persistence/repository/DesignReleaseDocumentRepository.java)
- [design-ab.cjs](../../load-tests/design-ab.cjs)
- [검증 절차](../testing.md) · DesignAB
