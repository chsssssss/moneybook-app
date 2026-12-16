# ADR-0004: 회계 모델 — 단일 거래 테이블 + 거래 효과 함수

- 상태: 확정 (스키마 설계 사용자 승인 2026-12-16). 세부 규칙은 `docs/ACCOUNTING_RULES.md`
- 관련: PLAN 5.1, C6, C7, Phase 2.2~2.4

## 결정

1. **DB는 단일 `ledger_transaction` 테이블**, 도메인은 유형별 `sealed interface Transaction`
   (Income·Expense·Transfer·Refund·CardPayment·BalanceAdjustment)으로 표현한다.
   유형마다 쓰는 열이 다르며, mapper(`feature/ledger/data/mapper/TransactionMapper`)가 필수 열을 검사한다.
2. **결제수단은 거래에 스냅샷으로 저장**한다(`payment_method` = ACCOUNT / CHECK_CARD / CREDIT_CARD,
   체크카드는 그때의 연결 계좌 ID를 `account_id`에). 카드 설정이 바뀌어도 과거 효과는 그대로다.
3. **환불은 원거래의 결제수단·카테고리를 복사**해 저장한다. 효과·통계 계산에 원거래 조회가 필요 없다.
4. 잔액·부채는 저장하지 않는다. 순수 함수 `assetEffectsOf(transaction)`(core/model)의 결과를
   `AssetAccountingEngine`(feature/asset/domain/service)이 기준일까지 합산한다.
5. 저장 전 검증은 `TransactionValidator`(순수 함수, 결과 타입)가 하고, 검증용 조회와 쓰기는
   `SaveTransactionUseCase`가 `TransactionRunner`(Room: 쓰기 연결의 IMMEDIATE 트랜잭션) 하나로 묶는다.
6. FK: 계좌·카테고리·원거래는 `ON DELETE RESTRICT`. 환불이 붙은 거래는 UseCase와 DB 양쪽에서 삭제가 막힌다.
   `card_id` FK는 카드 테이블이 생기는 Phase 5 마이그레이션에서 추가한다.
7. 금액 > 0은 도메인 검증으로 보장한다(Room 엔티티로는 CHECK 제약을 선언할 수 없다).

## 스키마 (DB 버전 2)

```
account(id PK, name, type, initial_balance, is_active, sort_order, created_at, updated_at)
category(id PK, name, type, is_active, sort_order, created_at, updated_at)        INDEX(type)
ledger_transaction(id PK, type, amount, date, payment_method, account_id → account,
  destination_account_id → account, card_id, category_id → category,
  original_transaction_id → ledger_transaction, direction, description, memo, created_at, updated_at)
  INDEX(date), (account_id), (destination_account_id), (card_id), (category_id), (original_transaction_id)
```

마이그레이션 `MIGRATION_1_2`(core/database/Migrations.kt)는 테이블·인덱스만 추가하고 `app_settings`는 건드리지 않는다.

## 기본 카테고리

`EnsureDefaultCategoriesUseCase`가 앱 시작 시(AppViewModel) 카테고리가 하나도 없을 때만 고정 ID
(`default-expense-food` 등)로 넣는다. 이름은 Compose 문자열 리소스에서 읽는다. 저장 뒤에는 사용자 데이터다.

## 대안

- 유형별 테이블 분리: 조회(달력·통계)마다 UNION이 필요하고, 환불·원거래 FK가 복잡해져 채택하지 않음.
- 잔액 열을 두고 증감: 수정·삭제·마이그레이션 때 불일치 위험(CLAUDE.md 불변식 위반)이라 채택하지 않음.
- Room AutoMigration: 생성 클래스가 플랫폼별 소스라 commonTest에서 SQL 수준 테스트가 어려워 수동 Migration 사용.
