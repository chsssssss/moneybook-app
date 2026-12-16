# ADR-0008: 날짜·ID·금액 저장 형식

- 상태: 확정
- 관련: PLAN 5.3, CLAUDE.md "데이터베이스"

## 결정

| 값 | Kotlin 타입 | DB 형식 | 예 |
|---|---|---|---|
| 금액 | `Long`(원) | INTEGER | `12000` |
| 비율 | `Int`(basis point, 100bp = 1%) | INTEGER | `350` = 3.5% |
| ID | `String`(UUID) | TEXT | `"3f2b…"` |
| 날짜 | `kotlinx.datetime.LocalDate` | TEXT, ISO-8601 | `"2026-12-16"` |
| 시각 | `kotlin.time.Instant` | INTEGER, epoch millis | `1797465600000` |

- 변환은 `core/database/DateTimeConverters`(`@ColumnTypeConverter`) 한 곳에서 한다.
- ISO 날짜 문자열은 사전순 = 날짜순이라 범위 조회·정렬에 그대로 쓸 수 있고, 백업 파일에서 읽기 쉽다.
- `createdAt`과 `updatedAt`은 분리한다. 거래 발생 날짜(`LocalDate`)와 생성 시각(`Instant`)도 분리한다.
- 현재 시각은 주입받은 `kotlin.time.Clock`으로 구한다. `Clock.System`은 Koin `coreModule`에서만 만든다.
- 금액·비율 계산에 `Float`/`Double`을 쓰지 않는다.
