# ADR-0009: 카드·실적 DB 스키마 (v4)

- 상태: 확정 (2026-12-17, 사용자 승인)
- 관련: PLAN Phase 5.1, ACCOUNTING_RULES 5.2~5.4, 명세 8·9장

## 결정

DB v4에서 다음을 추가한다.

| 테이블 | 내용 |
|---|---|
| `user_card` | 이름, 종류(CHECK/CREDIT), 연결·출금 계좌(FK account), 이용기간 시작일(1~28)·결제일(1~31, 비우면 미상환 총액만), 카탈로그 카드 ID(Phase 6, FK 없음), 활성 여부, 정렬 순서 |
| `card_performance_policy` | 사용자가 입력한 실적 정책 버전. 적용 시작 달(`YYYY-MM`), 실적 기간 방식, 취소 반영 달, 제외 항목(쉼표 목록). `UNIQUE(card_id, effective_from)` |
| `card_performance_tier` | 정책 버전별 구간 금액·이름. `UNIQUE(policy_id, amount)` |
| `card_performance_adjustment` | 카드·달별 수동 실적 보정(부호 있는 금액), 메모 |

- `ledger_transaction`에 `performance_override`(AUTO/INCLUDE/EXCLUDE), `exclusion_tags`(ExclusionType 쉼표 목록) 열을 추가한다. 기존 거래는 AUTO·빈 태그.
- `ledger_transaction.card_id`, `recurring_rule.card_id`에 `user_card` FK(RESTRICT)를 건다. 카드는 삭제하지 않고 비활성화한다.
- 실적 합계는 저장하지 않는다. 거래·정책·보정에서 매번 계산한다(명세 9.9).

## 마이그레이션

SQLite는 기존 테이블에 FK를 추가할 수 없어서 두 테이블을 새로 만들어 옮긴다(새 테이블 → 복사 → 기존 삭제 → 이름 변경 → 인덱스 재생성).
Room은 마이그레이션이 끝난 뒤 FK 검사를 켜므로, 마이그레이션 끝에 `PRAGMA foreign_key_check`로 위반이 없음을 확인하고 있으면 실패시킨다.
Phase 5 전에는 카드 UI가 없어 `card_id`가 채워진 거래가 없다.

## 대안

- 기존 테이블 재생성 없이 앱 코드로만 card_id 검증: 마이그레이션은 단순하지만 DB가 고아 참조를 막지 못한다. 채택하지 않음.
- 구간을 정책 행에 JSON으로 저장: 테이블 하나가 줄지만 금액 중복을 DB가 막지 못한다. 채택하지 않음.
