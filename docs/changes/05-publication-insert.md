# 최초 발행 시 중복 SELECT 제거

기준 브랜치 `feat/04-design-jsonb` → `perf/05-publication-insert`

## 배경과 변경

블로그와 게시글의 발행 포인터는 상위 객체의 ID를 직접 사용한다. 최초 저장 시에도 ID가 있어 JPA가 기존 행으로 판단하던 문제를 Persistable과 @Transient 신규 상태로 해결했다.

## 검증과 판단

신규 객체는 persist하고 로드·저장 후에는 신규 표시를 해제한다. 첫 발행에서 조회 1회 후 INSERT인지, 재발행에서 기존 포인터가 갱신되는지 확인한다.
