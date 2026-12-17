# ADR-0011 백업·복구 형식과 방식

- 상태: 확정 (2026-12-17, 사용자 승인 "제안대로 진행" — Phase 9 계획)
- 관련: PLAN.md 9.1, PLAN D6(백업 암호화는 v1.1), `feature/settings/data/backup/`

## 결정

### 범위
- 사용자 데이터 테이블 전체를 백업한다: app_settings, account, category, user_card, recurring_rule,
  ledger_transaction, scheduled_transaction, card_performance_policy·tier·adjustment, savings_product.
- 카드 카탈로그(card_product, card_product_revision, catalog_metadata)는 넣지 않는다. 앱 내장 JSON·업데이트로 다시 채워진다.
  사용자 카드는 상품 ID만 들고 있고 카탈로그에 FK가 없어서, 카탈로그 버전이 달라도 복구된다.
- 새 사용자 테이블을 만들면 `RoomBackupStore.USER_TABLES`에 넣는다. 테스트가 빠진 테이블을 찾는다.

### 파일 형식 (형식 버전 1)
- JSON 하나: `format`("moneybook-backup"), `formatVersion`, `schemaVersion`(DB 버전), `appVersion`, `createdAt`(ISO-8601),
  `tables`(테이블별 `name`·`columns`·`rows`).
- 값은 DB 저장 형식 그대로 쓴다: INTEGER → JSON 정수, TEXT → JSON 문자열, 빈 값 → null.
  엔티티별 DTO를 두지 않아 열이 늘어도 코드가 그대로다. 대신 형식이 DB 스키마에 묶인다(아래 버전 규칙).
- 암호화하지 않는다(D6, v1.1). 파일에는 금융 기록이 평문으로 들어간다는 점을 화면에서 알린다.

### 복구
- 순서: JSON 해석 → 구조 검증(형식·DB 버전, 테이블·열 이름과 순서, 행 길이) → 한 IMMEDIATE 트랜잭션에서 교체.
- 교체: `PRAGMA defer_foreign_keys = ON` → 자식 테이블부터 비우기 → 부모부터 넣기 → `PRAGMA foreign_key_check`.
  FK가 모두 RESTRICT라 지우기는 미뤄지지 않는다. 자기 참조 테이블(환불 → 원거래, 분할 규칙 → 이전 규칙)은
  참조되지 않는 행부터 반복해서 지운다.
- NOT NULL·UNIQUE·FK 위반이 하나라도 있으면 트랜잭션 전체를 롤백한다. 실패해도 기존 데이터는 그대로다.
- 합치기는 하지 않는다(전체 교체). 사용자 선택: 충돌 규칙 없이 원자적 롤백이 단순하다.

### 버전 규칙
- 복구는 백업의 DB 버전이 지금 앱과 같을 때만 한다. 다르면 `SchemaMismatch`로 거절한다.
- 앱 업데이트로 DB 버전이 오르면 옛 백업을 읽을 수 있게 변환기(이전 버전 → 현재)를 그때 추가한다.
  Room 마이그레이션 SQL을 임시 DB에 적용하는 방식을 우선 검토한다.

## 대안
- 엔티티별 `@Serializable` DTO: 열마다 코드가 늘고 스키마와 어긋나기 쉽다. 표 형식이 DB 제약 확인에도 그대로 쓰인다.
- SQLite 파일 복사: 플랫폼마다 DB 경로·WAL 처리가 달라지고 검증·부분 실패 처리가 어렵다.
