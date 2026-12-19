# PLAN.md — 가계부 앱 MVP 개발 계획

> 기준 문서: `docs/PROJECT_SPEC.md`
> 작성일: 2026-12-16 · 상태: **D1~D8 확정(2026-12-16)**, D9는 Phase 1에서 결정 — 남은 사용자 확인 항목은 `[결정 필요]`로 표시
> 이 문서는 명세 19.4의 `docs/ROADMAP.md` 역할을 대신한다. 진행 상황은 `PROGRESS.md`에 기록한다.

---

## 1. 요약

- **제품 목표**: 위플 가계부 수준의 입력 편의성 + 자산·예적금·카드 실적·정기 거래의 유기적 연동. Local-first, 서버·회원가입 없음.
- **MVP(v1.0) 정의**: "거래를 한 번 입력하면 가계부·자산·카드 실적·통계·예정 일정에 모두 반영된다"를 증명하는 최소 기능 + 양대 스토어 출시 요건.
- **핵심 품질 기준**: 금융 데이터 정합성. 4개 도메인 엔진(회계·반복 거래·카드 카탈로그·카드 실적)은 UI·DB와 분리된 순수 Kotlin으로 만들고 단위 테스트로 보증한다.
- **명세 대비 주요 변경(확정)**: Room 3 채택, DataStore 제외, Phase 순서 조정(반복 거래 → 카드 → 카탈로그), 회계·통계 정의 보완. (2.2절)

---

## 2. 명세 검토 결과

### 2.1 요구사항 분석

| 영역 | 핵심 요구 | 난이도 | 비고 |
|---|---|---|---|
| 가계부 | 달력, 거래 CRUD, 예정/확정 구분, 월 시작일 | 중 | 입력 UX가 사용 지속 여부를 결정 |
| 자산 | 잔액 계산, 이체, 보정, 순자산, 카드 부채 | 중 | 거래 유형별 "효과" 규칙이 핵심 |
| 예적금 | 납입 일정, 회차, 예상 이자, 만기·중도 해지 | 중 | 이자는 참고값 |
| 정기 거래 | 규칙 → 예정 거래 생성, 회차 수정·건너뛰기, 자동 확정 | 상 | 엣지 케이스가 가장 많음 |
| 카드 카탈로그 | GitHub JSON, 버전·해시 검증, 원자적 갱신 | 중 | 코드보다 **데이터 구축**이 병목 |
| 카드 실적 | 인정/제외/미확인 분류, 구간, 예정 실적, 환불 | 상 | 완전 자동화 불가 — 항상 "예상치" |
| 통계 | 월·연간, 이체·카드 대금 중복 제외 | 중 | 저축·환불 정의 확정 필요 |
| 백업 | JSON 백업·복구, CSV | 중 | 버전 관리·검증·롤백 |

명세는 전반적으로 일관되고 구현 가능하다. 아래는 최신 기술 상황 반영이 필요한 부분, 비효율적인 부분, 정의가 빠진 부분이다.

### 2.2 명세 대비 변경·보완 제안

| # | 명세 | 문제 | 제안 | 상태 |
|---|---|---|---|---|
| C1 | Room KMP | 2026-03 Room 3.0(`androidx.room3`) 발표, Room 2.x는 유지보수 모드. 3.0.x 안정판 배포 중 | 신규 프로젝트이므로 **Room 3** 채택. KSP 전용, 코루틴 우선(DAO는 `suspend`/`Flow`), SQLiteDriver(`BundledSQLiteDriver`) 필수. 대안: Room 2.x KMP(유지보수 모드), SQLDelight | **확정** (D2, 2026-12-16) |
| C2 | androidApp + shared 단일 모듈 | AGP 9부터 KMP 모듈에 `com.android.application`/`com.android.library`를 함께 쓸 수 없음 | 명세 구조(androidApp / shared / iosApp) 유지. shared는 `com.android.kotlin.multiplatform.library` 적용 | 명세와 일치 — 확정 |
| C3 | Navigation Compose | Navigation 3가 Android에서 안정판(1.2.x), CMP 1.10부터 지원. CMP용 아티팩트의 안정 여부는 미확인 | Phase 1에서 확인 후 결정: CMP용 Nav3 안정판이면 Nav3, 아니면 Navigation Compose(타입 세이프 라우트) | `[결정 필요]` Phase 1 (D9) |
| C4 | DataStore + `app_settings` 테이블 | 설정 저장소가 둘. 백업 대상·트랜잭션 경계 판단이 복잡해짐 | MVP는 DataStore 제외. 사용자 설정은 `app_settings`, 카탈로그 확인 시각 등은 `catalog_metadata`. 의존성 1개 감소, 백업에 자동 포함 | **확정** (D3, 2026-12-16) |
| C5 | Phase 순서: 카탈로그(4) → 카드(5) → 반복 거래(6) | 실적 엔진은 카탈로그 없이 만들 수 있음. 반대로 예정 실적·적금 납입·구독은 반복 거래 엔진에 의존 | 반복 거래(4) → 카드·실적(5) → 카탈로그(6). 카드 데이터 구축은 병렬 트랙(7장) | **확정** (D4, 2026-12-16) — 6장에 반영됨 |
| C6 | 체크카드 지출 = 연결 계좌 출금 | 카드의 연결 계좌를 나중에 바꾸면 과거 잔액이 소급 변경됨 | 거래 저장 시점의 계좌 ID를 거래에 함께 저장(스냅샷) | 정합성 보완 — 권장 |
| C7 | 잔액 보정(`BALANCE_ADJUSTMENT`) | "금액은 양수" 원칙과 증감 방향 표현이 충돌 | 금액은 항상 양수, 보정 거래만 `direction`(INCREASE/DECREASE) 사용. UX는 "실제 잔액 입력 → 차액 자동 계산" | 권장 |
| C8 | 반복 규칙 "전체 변경" | 주기·날짜가 바뀌면 회차 식별자가 흔들려 중복·누락 위험 | 일정이 바뀌는 수정은 **규칙 분할**(기존 규칙을 변경일 전날 종료 + 새 규칙, `previousRuleId` 연결). 금액·카테고리만 바뀌면 미확정·미수정 회차만 갱신 | **확정** (2026-12-16, ADR-0005) |
| C9 | 예상 청구 금액 | 카드사별 이용기간 정보가 카탈로그 스키마에 없음 | MVP: 사용자가 카드별 이용기간 시작일을 입력하면 계산, 미입력 시 미상환 총액 표시. 상세 청구·할부는 v1.1 (명세 10장 방침과 일치) | 권장 |
| C10 | 기간 개념 | 월 시작일(통계) / 카드 실적 기간 / 카드 이용기간(청구)이 섞일 위험 | 세 기간을 `ACCOUNTING_RULES.md`에 따로 정의하고 코드에서도 타입을 분리 | 권장 |
| C11 | 홈 화면 위젯(Phase 10) | iOS 위젯은 WidgetKit(Swift/SwiftUI)만 가능, Compose로 그릴 수 없음. 위젯 프로세스가 앱 DB에 직접 접근하면 동시성 위험 | 앱이 요약 스냅샷(JSON)을 App Group 컨테이너에 쓰고 위젯은 그것만 읽는 방식. Android는 Glance | v1.1 설계 메모 |
| C12 | 백업 암호화 | KMP 공통 암호화 API가 없음(라이브러리 도입 또는 플랫폼별 구현 필요) | MVP: 비암호화 JSON + 민감 정보 경고 문구. v1.1: 비밀번호 기반 암호화(라이브러리 도입 시 ADR) | **확정** (D6, 2026-12-16) |
| C13 | GitHub JSON 배포 | raw 파일은 캐시·가용성 보장이 없고, 앱-스키마 호환 정보가 부족 | GitHub Pages 배포 권장, manifest에 `minAppVersion` 추가, 앱 내장 JSON은 실제 배포된 catalogVersion과 동일하게 유지 | 권장 |
| C14 | 통계 정의 누락 | 저축액, 환불 반영 시점이 정의되지 않음 | 저축 = 저축성 계좌로의 이체 입금 합계(인출·만기 회수는 별도 표시). 환불 = **환불일** 기준으로 원거래 카테고리 지출에서 차감 | **확정** (D5, 2026-12-16) |
| C15 | 앱 이름·식별자 | "위플"은 타사 상표. applicationId/Bundle ID는 출시 후 변경 불가 | 스토어 노출 문구·리소스에 "위플" 사용 금지(UX 참고로만). 앱 이름 **미리가계부**(2026-12-19 머니북에서 변경), applicationId·Bundle ID **`io.github.chsssssss.moneybook`**(양 플랫폼 동일) | **확정** (D1, 2026-12-16) |

### 2.3 잠재적인 기술 문제와 대응

| # | 리스크 | 영향 | 대응 |
|---|---|---|---|
| R1 | 카드 상품 데이터 확보·정확성·권리 | 상 | 공식 상품설명서 기준 수작업 검증, 출처·확인일 필수, 이미지·설명문은 권리 확인 전 미사용, 검증된 카드만 배포(개수보다 정확성) |
| R2 | 실적 규칙 자동화 한계(매입일 기준, 해외·간편결제 제외, 할부 분할 인정 등) | 상 | MVP 지원 범위 명시(달력월·승인일·태그 기반 제외). 그 외는 UNKNOWN + notes + 수동 보정. 모든 수치에 "예상" 표기 |
| R3 | iOS Compose 한글 입력(조합·백스페이스·커서) | 중 | Phase 1 스파이크로 실기기 검증. CMP 1.11의 UIView 기반 텍스트 입력(실험적, opt-in)과 비교. 금액은 자체 숫자 키패드로 IME 의존 제거 |
| R4 | Room 3가 새 메이저 버전 | 중 | 안정판만 사용, Phase 1에서 iOS 실기기 확인, 스키마 내보내기·마이그레이션 테스트를 처음부터 |
| R5 | 백그라운드 실행 시점 미보장 | 중 | 앱 실행·포그라운드 복귀 시 따라잡기(catch-up) 처리 (명세 6.8과 동일) |
| R6 | 반복 거래 엣지 케이스(월말·윤년·규칙 수정·중복) | 중 | 순수 함수 생성기 + `UNIQUE(rule_id, occurrence_index)` + 경계값 테스트 |
| R7 | Google Play 신규 개인 계정: 비공개 테스트 12명 이상 × 14일 연속 | 일정 | Phase 8부터 테스터 모집(여유분 포함 15~20명), Phase 9 시작과 동시에 비공개 테스트 트랙 운영 |
| R8 | iOS 개인정보 보호 매니페스트 | 출시 차단 | CMP 바이너리에 fstat/stat/mach_absolute_time 사용 가능 → `PrivacyInfo.xcprivacy`에 사유 기재 |
| R9 | DB 손상·마이그레이션 실패 | 상 | 파괴적 마이그레이션 금지, 마이그레이션 테스트, 백업 복구 경로 |
| R10 | 기기 변경 시 데이터 이전 | 중 | 계정이 없으므로 OS 백업(Android 자동 백업, iCloud 기기 백업)이 유일한 자동 경로. 실기기 복원 테스트로 확인 + 수동 백업 파일 병행 |
| R11 | CI 비용(macOS 러너) | 하 | PR은 Linux에서 공통·Android만, iOS 빌드·테스트는 main·수동 실행 또는 로컬 |

---

## 3. MVP 범위 (v1.0)

### 3.1 포함

| 영역 | 포함 기능 |
|---|---|
| 가계부 | 월간 달력(날짜별 수입·지출·저축 합계, 예정 표시), 일별·전체 내역, 거래 등록·수정·삭제·복사, 6개 거래 유형, 카테고리 관리(기본 카테고리 제공), 최근 카테고리·결제수단, 월 시작일, 기본 검색·필터 |
| 자산 | 현금·입출금·정기예금·정기적금·자유적금·기타, 초기 잔액, 계좌별 내역·잔액, 이체, 잔액 보정, 전체 자산·카드 부채·순자산, 유형별 구성 비율 |
| 정기 거래 | 정기 수입, 고정 지출(고정/변동 금액), 구독(무료 체험 종료일, 월·연 환산 비용), 정기 이체, 매일·매주·매월·매년 + N 간격, 12개월 예정 생성, 확정·건너뛰기·회차 수정·규칙 분할, 일시정지·종료·해지, 자동 확정(옵트인), 앱 실행 시 누락 처리 |
| 카드 | 직접 등록·카탈로그 검색 등록, 결제일·출금 계좌·이용기간, 카드 부채·대금 상환, 예상 청구 금액(이용기간 설정 시), 실적 엔진(달력월·승인일 기준, 태그 기반 제외, 수동 포함·제외, 월별 보정, 환불 연결, 예정 실적, 전월/이번 달 구분, 구간 계산), 혜택 정보 표시(계산 없음) |
| 카드 카탈로그 | JSON Schema·검증 스크립트·GitHub 배포, 앱 내장 데이터, 24시간 주기·수동 업데이트, 해시·스키마 검증, 원자적 갱신, revision 보존, 로컬 검색 |
| 예적금 | 상품 등록, 납입 일정 자동 생성, 회차·누적 원금, 다음 납입일, 예상 이자(세전·세후, 참고용), 만기·중도 해지 처리 |
| 통계 | 월간(명세 11.1 전체), 연간(월별 수입·지출·저축, 합계, 카테고리별, 연간 구독 비용) |
| 데이터 | JSON 전체 백업·복구(버전, 검증, 실패 시 기존 데이터 유지), CSV 내보내기 |
| 공통 | 라이트·다크 모드, DB 마이그레이션 |

### 3.2 v1.1 이후로 미루는 기능

- 할부 상세(회차·잔여 원금), 카드사별 상세 청구 — MVP는 할부 거래를 승인일에 전액 1건으로 기록
- 혜택별 할인 한도 계산
- 매입일 기준 실적, 카드 이용기간 기준 실적 기간
- 알림(결제 예정일·만기·실적 마감)
- 홈 화면 위젯 (C11)
- 앱 잠금(생체 인증·PIN) — 일정 여유가 있으면 Phase 9로 당김
- 백업 암호화 (C12)
- 연간 자산 변화 추이 차트
- 위플 데이터 가져오기 (형식·이용 가능 여부 확인 후)
- 클라우드 동기화, 카탈로그 API 서버

### 3.3 계속 제외 (명세 1.4)

AI 소비 분석, 소비 만족도 평가, 하루 사용 가능 금액, 월말 예상 잔액, 절약 코칭, 저축 목표, 공동 가계부, 커뮤니티, 마이데이터, 실거래 자동 수집, 백엔드 서버·회원가입.

---

## 4. 기술 스택 확정안 (2026-12 기준)

| 구분 | 선택 | 메모 |
|---|---|---|
| Kotlin | Room 3·CMP가 요구하는 버전(최소 2.2) 이상의 최신 안정판 | 정확한 버전은 Phase 1 호환표로 확정(ADR-0001) |
| UI | Compose Multiplatform 최신 안정판(현재 1.12.x) | 1.13은 베타 — 사용하지 않음 |
| 빌드 | AGP 9.x, shared에 `com.android.kotlin.multiplatform.library` | androidApp 분리 구조 (C2) |
| DB | Room 3(`androidx.room3`) + `androidx.sqlite:sqlite-bundled` | C1 |
| DI | Koin | |
| 네트워크 | Ktor Client (Android: OkHttp, iOS: Darwin 엔진) | 카탈로그 GET 전용 |
| 직렬화 | kotlinx.serialization | 카탈로그·백업 JSON |
| 날짜·시간 | kotlinx-datetime(`LocalDate` 등) + kotlin.time(`Instant`, `Clock`) | |
| ViewModel | JetBrains lifecycle-viewmodel (KMP) | |
| 내비게이션 | Navigation 3 또는 Navigation Compose | C3 |
| 설정 | Room 테이블 | C4 (DataStore 제외) |
| 차트 | Compose Canvas | 외부 차트 라이브러리 없음 |
| 테스트 | kotlin-test, kotlinx-coroutines-test | 추가 라이브러리는 ADR |
| CI | GitHub Actions | |

원칙: 알파·베타 라이브러리 금지, 모든 버전은 `gradle/libs.versions.toml` 한 곳에서 관리, 버전 결정 근거는 ADR-0001에 기록.

---

## 5. 핵심 설계 결정 (ADR 후보)

| ADR | 제목 | 시점 |
|---|---|---|
| 0001 | 기술 버전·호환 매트릭스 | Phase 1 |
| 0002 | Room 3 채택 (C1) | Phase 1 |
| 0003 | 내비게이션 라이브러리 (C3) | Phase 1 |
| 0004 | 회계 모델: 단일 거래 테이블 + 거래 효과 함수 | Phase 2 |
| 0005 | 반복 거래: 예정 거래 실체화 + 회차 번호 + 규칙 분할 | Phase 4 |
| 0006 | 설정 저장소 (C4) | Phase 1 |
| 0007 | 카드 카탈로그 배포·검증 (C13) | Phase 6 |
| 0008 | 날짜·ID·금액 저장 형식 | Phase 1 |

### 5.1 ADR-0004 초안: 거래 유형별 효과

DB는 단일 `ledger_transaction` 테이블, 도메인은 유형별 `sealed interface`로 표현하고 mapper에서 필수 필드를 검증한다. 자산·통계·실적은 순수 함수 `effectsOf(transaction)`의 결과를 합산해서 계산한다.

| 유형 | 필수 필드 | 자산 효과 | 통계·실적 |
|---|---|---|---|
| INCOME | accountId, categoryId(수입) | 계좌 + | 수입 |
| EXPENSE (현금·계좌) | accountId, categoryId(지출) | 계좌 − | 지출 |
| EXPENSE (체크카드) | cardId, accountId(저장 시점 스냅샷), categoryId | 계좌 − | 지출, 카드 실적 |
| EXPENSE (신용카드) | cardId, categoryId | 카드 부채 + | 지출, 카드 실적 |
| TRANSFER | accountId, destinationAccountId(서로 다름) | 출금 −, 입금 + | 입금 계좌가 저축성이면 저축 |
| REFUND | originalTransactionId | 원거래 대상에 반대 효과 | 원거래 카테고리 지출 차감, 원거래 카드 실적 차감 |
| CARD_PAYMENT | accountId, cardId(신용카드) | 계좌 −, 카드 부채 − | 없음 |
| BALANCE_ADJUSTMENT | accountId, direction | 계좌 ± | 없음 |

- 금액은 항상 양수(`Long`, 원). 환불 합계 ≤ 원거래 금액.
- 카드 부채 = 신용카드 지출 − 해당 카드 환불 − 카드 대금 상환. 음수면 "선결제·초과 상환"으로 표시.

### 5.2 ADR-0005 초안: 반복 거래

- 생성기는 순수 함수: `(rule, 기간) → List<Occurrence(index, date)>`. 월말 보정(31일 → 해당 월 말일), 윤년 처리.
- 예정 거래 실체화 범위: 이번 달 1일 ~ 12개월 뒤 말일. 앱 실행·포그라운드 복귀 시 범위 연장(멱등).
- 회차 식별자 = 규칙 시작일 기준 회차 번호(`occurrence_index`), `UNIQUE(rule_id, occurrence_index)`.
- 회차 개별 수정 시 `isModified = true` → 규칙 변경 시에도 덮어쓰지 않음.
- 확정 = 하나의 DB 트랜잭션에서 (거래 생성 + 예정 거래 상태 CONFIRMED + 거래 ID 연결).
- 따라잡기 순서: ① 범위 연장 ② 자동 확정 대상(옵트인 + 고정 금액 + 날짜 도래) 확정 ③ 기한 지난 PENDING은 "확인 필요"로 표시.

### 5.3 ADR-0008 초안: 저장 형식

- 금액: `Long`(원). 비율: basis point `Int`(100bp = 1%).
- ID: UUID 문자열(TEXT).
- `LocalDate`: ISO-8601 TEXT(`2026-12-16`) — 정렬·범위 조회 가능, 백업 파일 가독성.
- `Instant`: epoch millis INTEGER. `createdAt`/`updatedAt` 분리.

---

## 6. 단계별 구현 계획

각 Phase는 "완료 기준"을 모두 만족해야 다음 Phase로 넘어간다. 진행 체크는 `PROGRESS.md`에서 한다.

### Phase 1 — 프로젝트 초기 설정 + 기술 검증

**목표**: 두 플랫폼에서 빈 앱이 돌아가고, 이후 Phase의 기술 리스크(Room 3, 한글 입력, 내장 JSON, 내비게이션)를 미리 확인한다.

- 1.0 확정된 결정 적용: 앱 이름(가칭) 머니북, applicationId·Bundle ID `io.github.chsssssss.moneybook`, Android minSdk 26, iOS 16.0(D1·D7). iOS 16.0이 CMP 최소 지원 버전 이상인지 확인하고, 아니면 사용자에게 보고
- 1.1 개발 환경 확인: macOS(Apple Silicon), Xcode 26.x, Android Studio 최신 안정판 + Kotlin Multiplatform 플러그인, Android SDK 36, JDK(Android Studio 내장), iOS 시뮬레이터, Git·GitHub
- 1.2 프로젝트 생성: KMP 마법사(Android + iOS, 공유 UI) → AGP 9 구조(androidApp / shared / iosApp)로 정리, 명세 14장 패키지 구조 생성, Git 저장소, `.gitignore`(local.properties, CLAUDE.local.md, 키스토어, build/)
- 1.3 버전 카탈로그: 최신 안정판 + 상호 호환 확인 → ADR-0001
- 1.4 Room 3: `AppDatabase` + `@ConstructedBy`, Android·iOS 빌더(iOS는 Application Support 경로 검토), `BundledSQLiteDriver`, `schemaDirectory`, `LocalDate`/`Instant` 컨버터, 첫 테이블 `app_settings` + DAO → ADR-0002, 0006, 0008
- 1.5 Koin: 공통 모듈 + 플랫폼 모듈, Android Application·iOS 진입점에서 시작, ViewModel 주입
- 1.6 내비게이션: 하단 탭 5개(가계부·통계·자산·카드·정기관리) + 상단 검색·설정, 빈 화면, 탭별 상태 유지 → ADR-0003
- 1.7 디자인 시스템: 테마(라이트·다크, 시스템 설정 추종), 의미 색상(수입 파랑·지출 빨강·저축 초록·예정은 연한 색 + "예정" 라벨), 타이포·간격 토큰, `MoneyFormatter`(Long → "1,234,567원"), `AmountText`
- 1.8 테스트 환경: kotlin-test, coroutines-test, `MoneyFormatter` 테스트, DAO 테스트 방식 결정(JVM 타깃 추가 / iOS 시뮬레이터 테스트 / Android 계측 테스트 중 선택)
- 1.9 기술 검증 스파이크: (a) iOS 한글 입력 — 기본 입력 vs CMP 네이티브 텍스트 입력(opt-in) (b) Room 3 iOS 실기기 동작 (c) `composeResources/files`의 내장 JSON 읽기 (d) 내비게이션 선택
- 1.10 CI: GitHub Actions — Linux에서 공통·Android 테스트 + Android 빌드, macOS 잡은 main·수동 실행
- 1.11 문서: README, `docs/ARCHITECTURE.md`, ADR, CLAUDE.md의 "명령어" 절 갱신
- 1.12 GitHub 저장소 push → Claude Code 프로젝트 생성·지침 설정 (9.2). 이후 Phase는 프로젝트 스레드로 진행

**완료 기준**
- Android 에뮬레이터·iOS 시뮬레이터에서 실행, 5개 탭 이동, 다크 모드 동작
- 두 플랫폼에서 `app_settings` 쓰기 → 앱 재시작 → 읽기 확인
- 테스트 명령 통과, CI(Linux) 통과
- 스파이크 결과와 확정 버전이 `PROGRESS.md`에 기록됨

### Phase 2 — 핵심 금융 도메인

**목표**: 회계 규칙을 문서·코드·테스트로 고정한다.

- 2.1 `docs/ACCOUNTING_RULES.md`: 거래 유형별 효과(5.1), 기간 3종 정의(C10), 통계 정의(C14) → **사용자 확인**
- 2.2 도메인 모델: `Transaction`(sealed), `Account`, `Category`, 검증 결과 타입
- 2.3 Asset Accounting Engine: `effectsOf`, 계좌 잔액, 전체 자산, 순자산, 카드 부채(골격)
- 2.4 DB 스키마 v1: `account`, `category`, `ledger_transaction`(FK, Index), mapper, Repository 인터페이스·구현, UseCase 단위 트랜잭션 경계
- 2.5 기본 카테고리 시드(수입·지출)
- 2.6 테스트: 명세 17.1 (카드 항목은 Phase 5에서 완성) → ADR-0004

**완료 기준**: 17.1 테스트(카드 제외) 통과, ACCOUNTING_RULES 합의 완료.

### Phase 3 — 기본 가계부 UI

- 3.1 달력: 월 이동, 날짜별 수입·지출·저축 합계, 오늘 표시
- 3.2 일별 내역, 전체 내역(페이징)
- 3.3 거래 입력: 유형 탭, **자체 숫자 키패드**, 유형별 필드만 노출, 최근 카테고리·결제수단, 복사
- 3.4 카테고리 관리: 추가·수정·비활성화·정렬
- 3.5 자산 목록·상세: 잔액, 계좌별 내역, 이체, 잔액 보정(실제 잔액 입력 → 차액 계산)
- 3.6 월 시작일 설정, 빈 상태·오류 상태

**완료 기준**: 두 플랫폼 실기기에서 거래 입력 → 달력·자산 즉시 반영. 지출 입력 기본 흐름(금액 → 카테고리 → 저장) 3단계 이내.

### Phase 4 — 반복 거래 + 정기관리

- 4.1 `recurring_rule`, `scheduled_transaction` 스키마 (Migration 1 → 2 + 테스트)
- 4.2 Recurring Transaction Engine: 매일·매주·매월·매년, N 간격, 월말·윤년, 시작·종료일
- 4.3 예정 거래 표시(달력·정기관리), 확정·건너뛰기·회차 수정, 규칙 수정(분할), 일시정지·종료·해지(미래 예정 취소)
- 4.4 자동 확정(옵트인), 변동 금액 수동 확정, 앱 시작·복귀 시 따라잡기
- 4.5 정기관리 탭: 정기 수입, 고정 지출, 구독(무료 체험 종료일, 월·연 환산 비용), 자동이체
- 4.6 테스트: 명세 17.2 전부 → ADR-0005

**완료 기준**: 17.2 통과, 미래 달력에 예정 거래 표시, 확정 시 자산·통계 반영.

### Phase 5 — 카드 관리 + 실적 엔진

- 5.1 `user_card`, `card_performance_adjustment`, 직접 등록용 사용자 실적 정책 저장
- 5.2 직접 등록, 결제일·출금 계좌·이용기간 설정
- 5.3 카드 부채, 카드 대금 상환(CARD_PAYMENT), 예상 청구 금액(C9)
- 5.4 Card Performance Engine: 정책 입력 → 인정·제외·미확인 분류 → 환불 반영 → 합계·구간, 예정 실적(PENDING 예정 거래), 전월/이번 달
- 5.5 거래 입력에 실적 태그·수동 포함/제외(카드 선택 시에만 노출)
- 5.6 카드 목록·상세 화면(명세 8.3·8.4, 할부 제외)
- 5.7 테스트: 명세 17.3 전부 + 17.1 카드 항목

**완료 기준**: 17.3 통과, 명세 9.6 예시 수치가 테스트로 재현됨.

### Phase 6 — 카드 카탈로그

- 6.1 `moneybook-card-catalog` 저장소: manifest·card-product JSON Schema, 검증 스크립트(ID 중복, 필수 필드, 정수 단위), GitHub Actions(검증 → sha256 계산 → 릴리스), GitHub Pages 배포
- 6.2 앱: DTO·파서, 검증기, 최초 실행 시 내장 JSON 적재, manifest 확인(24시간·수동), 다운로드 → 해시 → 스키마 검증 → 원자적 갱신, revision 보존, 다운그레이드 금지
- 6.3 로컬 검색: 이름·별칭·카드사, 공백·대소문자 정규화
- 6.4 상품 검색 등록 플로우: 상품 정책 → UserCard, 사용자 지정 설정은 덮어쓰지 않음
- 6.5 테스트: 명세 17.4 전부 → ADR-0007

**완료 기준**: 17.4 통과, 오프라인에서 검색·등록 가능, 업데이트 실패 시 기존 데이터 유지.

### Phase 7 — 예적금

- 7.1 `savings_product` 스키마, 등록 화면(정기예금·정기적금·자유적금)
- 7.2 납입 규칙 = 반복 이체 규칙 자동 생성, 회차·누적 원금, 다음 납입일
- 7.3 예상 이자(단리·복리, 세전·세후) — 세율은 구현 시점에 공식 출처로 확인 후 상수화하고 출처를 주석으로 남김, "참고용" 표시
- 7.4 만기 예정 거래(원금 이체 + 이자 수입은 실제 금액 확인 후 확정), 중도 해지
- 7.5 테스트: 납입 회차, 만기 원금·이자 분리, 중도 해지, 이자 계산 경계값

### Phase 8 — 통계·검색·통합

- 8.1 월간 통계(명세 11.1), 연간 통계(3.1 범위)
- 8.2 Canvas 차트(도넛, 막대)
- 8.3 거래 검색·필터
- 8.4 연동 시나리오(명세 15.1~15.3) 통합 테스트
- 8.5 UX 다듬기, 큰 글씨 설정 대응
- 8.6 비공개 테스트 테스터 모집 시작(병렬 트랙 T2)

### Phase 9 — 안정화·출시

- 9.1 백업·복구(JSON, 버전, 검증, 실패 시 롤백), CSV 내보내기
- 9.2 마이그레이션 테스트, 성능 점검(거래 1만 건 기준 달력·통계 응답)
- 9.3 실기기 테스트(두 플랫폼), 다크 모드·OS 백업 복원 점검
- 9.4 스토어 준비: 개인정보처리방침(GitHub Pages), 스토어 문구·스크린샷, Google Play 데이터 보안 양식·금융 기능 선언, App Store 개인정보 항목, `PrivacyInfo.xcprivacy`, targetSdk 36, Xcode 26 빌드
- 9.5 Google Play 비공개 테스트 12명 이상 × 14일 연속 → 프로덕션 액세스 신청 / TestFlight → App Store 심사

### Phase 10 — v1.1 이후

3.2절 목록. 우선순위는 출시 후 사용자 피드백으로 정한다.

---

## 7. 병렬 트랙

**T1. 카드 데이터 구축 (사용자 주도, Phase 2부터)**
대상 카드 선정 → 공식 상품설명서 확보 → 스키마에 맞춰 입력 → 교차 검증 → 출처·확인일 기록.
Claude는 스키마·검증 스크립트·입력 양식만 돕고, 혜택·실적 조건을 추측해서 채우지 않는다.

**T2. 스토어 준비 (Phase 8부터)**
Apple Developer Program 가입, Google Play Console 계정 확인(2023-11-13 이후 만든 개인 계정이면 12명 × 14일 비공개 테스트 필요), 테스터 15~20명 확보, 개인정보처리방침 초안.

---

## 8. 결정 사항

2026-12-16 사용자가 D1~D8을 제안대로 확정했다. D9만 남아 있다.

| # | 항목 | 결정 | 상태 |
|---|---|---|---|
| D1 | 앱 이름, applicationId, Bundle ID | 미리가계부(12-19 머니북에서 변경) / `io.github.chsssssss.moneybook` (양 플랫폼 동일) | 확정 |
| D2 | Room 3 채택 (C1) | 채택 | 확정 |
| D3 | DataStore 제외 (C4) | 제외, 설정은 `app_settings` 테이블 | 확정 |
| D4 | Phase 순서 변경 (C5) | 반복 거래(4) → 카드·실적(5) → 카탈로그(6) | 확정 |
| D5 | 저축·환불 통계 기준 (C14) | 저축 = 저축성 계좌 이체 입금 합계(인출·만기 회수 별도), 환불 = 환불일 기준 원거래 카테고리 지출 차감 | 확정 |
| D6 | 백업 암호화 시점 (C12) | v1.1 (MVP는 비암호화 JSON + 경고 문구) | 확정 |
| D7 | 최소 지원 버전 | Android minSdk 26, iOS 16.0 | 확정 (Phase 1에서 CMP 최소 지원 버전 확인) |
| D8 | 앱 잠금 MVP 포함 여부 | v1.1, 여유 있으면 Phase 9 | 확정 |
| D9 | 내비게이션 (C3) | Phase 1 확인 후 결정 | `[결정 필요]` |

---

## 9. Claude 활용 방식 (Claude Pro)

### 9.1 도구별 역할

| 도구 | 쓰임 |
|---|---|
| **Claude Code 프로젝트** (코디네이터 + 스레드) | 개발의 중심. 작업을 스레드로 나눠 진행하고 폰에서 확인·지시. GitHub(github.com) 저장소 필요. 터미널 CLI·IDE 확장에서는 쓸 수 없고 claude.ai/code, 데스크톱 앱 Code 탭, 모바일 앱에서 사용 |
| └ 클라우드 스레드 | 도메인 엔진, 순수 Kotlin 테스트, 문서, 카드 카탈로그 저장소 작업. 맥이 아니므로 **iOS 빌드·시뮬레이터 불가**. 저장소의 `CLAUDE.md`는 읽지만 `.claude/settings.json`의 훅·권한 규칙은 적용되지 않음 |
| └ 내 맥에서 실행하는 스레드 | 프로젝트 생성, 빌드·실행, iOS 시뮬레이터·실기기 확인, UI 작업. 맥이 켜져 있고 데스크톱 앱(또는 `claude remote-control`)이 실행 중일 때만 동작 |
| 로컬 Claude Code (데스크톱 Code 탭, 터미널, IDE 확장) | 스레드 없이 직접 붙어서 작업할 때. Android Studio 내장 터미널에서 CLI 실행 가능 |
| claude.ai 클래식 프로젝트 "가계부" | 설계 토론, 명세 질의. 스레드 없음 |

### 9.2 Claude Code 프로젝트 설정 순서

1. Phase 1.2에서 맥에 프로젝트를 만들고 GitHub 저장소에 push한다(CLAUDE.md, PLAN.md, PROGRESS.md, `docs/PROJECT_SPEC.md` 포함). Claude GitHub App 설치, push 권한 확인.
2. Code 탭 → Projects → New project: 이름, 목표 한 줄("PROJECT_SPEC.md의 MVP를 출시 가능한 수준으로 구현"), 저장소 추가.
3. Project settings → General → Project instructions에 9.3 내용을 붙여넣는다.
4. 맥 스레드용: 데스크톱 앱 Settings → Code에서 "Let your phone and claude.ai start sessions here"(한국어 화면에서는 이름이 다를 수 있음)를 켜고 저장소 폴더를 추가. 필요하면 "Keep this computer awake for Remote Control"도 켠다. 같은 폴더에서 스레드 두 개가 동시에 돌면 서로 덮어쓸 수 있으므로 Worktree 옵션을 켠다.
5. 작업은 `PROGRESS.md`의 "다음 작업" 단위로 보낸다.

### 9.3 프로젝트 지침 초안 (Project instructions에 붙여넣기)

```text
이 프로젝트는 Kotlin Multiplatform(Android·iOS) Local-first 가계부 앱을 GitHub 저장소 <owner>/<repo>에서 개발한다.
요구사항은 docs/PROJECT_SPEC.md, 범위와 단계는 PLAN.md, 진행 상황은 PROGRESS.md, 작업 규칙은 CLAUDE.md를 따른다.

- main에서 브랜치를 만들고 스레드마다 draft PR 하나를 연다. 브랜치 이름: phase<번호>/<작업>.
- 동시에 실행하는 스레드는 최대 2개. 같은 파일(DB 스키마·마이그레이션, Koin 모듈, 내비게이션, libs.versions.toml)을 건드리는 작업은 동시에 돌리지 않는다.
- iOS 빌드, 시뮬레이터·실기기 확인, 화면 확인이 필요한 작업은 내 맥에서 실행한다.
- 완료라고 하기 전에 실행한 테스트·빌드 명령과 결과 요약을 마지막 메시지에 붙인다. 실행하지 못한 검증은 못 했다고 적는다.
- 저장소·비밀값·도구 등 필요한 것이 없으면 무엇이 없는지 첫 메시지에 적고 멈춘다. 추측이나 목업으로 대신하지 않는다.
- 다음은 먼저 물어본다: DB 스키마 변경, 새 라이브러리, 구조 변경, PLAN.md의 [결정 필요] 항목, 머지·force-push·CI 설정 변경.
- PROGRESS.md는 PR을 머지한 뒤 별도로 갱신한다(동시 PR 충돌 방지).
- 카드 혜택·실적 조건, 금리, 세율 같은 금융 데이터는 추측해서 만들지 않는다.
```

### 9.4 사용량 관리

- Claude와 Claude Code는 같은 한도를 공유한다(5시간 세션 한도 + 주간 한도).
- 프로젝트는 단일 세션보다 한도를 빨리 쓴다(특히 Pro). 스레드는 동시에 1~2개, 작은 질문은 코디네이터가 직접 답하게, 오래 쉰 스레드에 이어 붙이기보다 새 스레드로.
- 큰 작업은 "설계 요약 → 승인 → 구현" 순서로 진행해 재작업을 줄인다.
- 셸에 `ANTHROPIC_API_KEY` 환경 변수가 있으면 로컬 Claude Code가 구독 대신 API 키로 인증되어 별도 과금된다.
