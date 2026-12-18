# ADR-0012 거래 '수입·지출에서 제외'

- 상태: 확정 (2026-12-18, 사용자 승인 "제안대로 진행")
- 관련: ACCOUNTING_RULES 6.4, DB v7 (`ledger_transaction.excluded_from_stats`)

## 배경
사용자는 계좌 잔액보다 "얼마나 썼는지" 수입·지출 관리를 원한다. 친구 대신 낸 돈, 회사 경비처럼
돈은 나갔지만 내 소비로 보고 싶지 않은 거래를 통계에서 빼고 싶다는 요청이 있었다.

## 결정
- 거래에 `excluded_from_stats`(INTEGER 0/1, NOT NULL) 열을 추가한다(DB v6 → v7). 기존 거래는 0.
- 지출·수입만 입력 화면에서 켜고 끌 수 있다. 환불은 원거래 지출의 값을 복사하고, 지출 값을 바꾸면
  환불도 같은 트랜잭션에서 맞춘다(`setRefundsExcluded`).
- 제외한 거래는 계좌 잔액·카드 부채·카드 실적에는 그대로 반영하고, `LedgerTotals`와 `StatisticsEngine`의
  모든 합계·비중에서만 뺀다.
- 마이그레이션은 v4와 같이 테이블을 새로 만들어 옮긴다. `ALTER TABLE ADD COLUMN`은 열 정의를 FK 절 뒤에 붙여
  Room이 만드는 SQL과 달라지기 때문이다(`RoomSchemaMatchTest`).

## 결과
- 백업은 DB 버전이 같아야 복구되므로(ADR-0011) v6에서 만든 백업 파일은 v7 앱에서 복구할 수 없다.
- 카드 실적에서도 빼는 선택지는 사용자 선택에 따라 넣지 않았다.
