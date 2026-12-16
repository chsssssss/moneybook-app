# CLAUDE.md

Kotlin Multiplatform(Android·iOS) Local-first 가계부 앱. 서버·회원가입 없음. 카드 상품 정보만 GitHub JSON으로 배포한다.
답변·문서·커밋 메시지는 한국어, 코드 식별자는 영어.

## 먼저 읽을 것

- `PROGRESS.md` — 현재 Phase, 다음 작업, 결정 로그. **작업 시작 전에 항상 확인.**
- `PLAN.md` — MVP 범위, Phase별 작업·완료 기준, 명세 대비 변경 사항(C1~C15), 결정 필요 사항(D1~D9).
- `docs/PROJECT_SPEC.md` — 전체 요구사항(약 1,600줄). 통째로 읽지 말고 작업과 관련된 절만 읽는다.
  주요 절: 5 가계부·자산·예적금 / 6 정기 거래 / 7 카드 카탈로그 / 8 사용자 카드 / 9 실적 엔진 / 11 통계 / 12 DB / 14 패키지 / 17 테스트
- `docs/ACCOUNTING_RULES.md` — 거래 유형별 자산·통계 효과(Phase 2에서 작성). 금융 로직을 바꾸기 전에 반드시 확인.
- `docs/adr/` — 확정된 설계 결정.

우선순위: ADR과 PLAN.md의 확정 항목 > PROJECT_SPEC.md. `[결정 필요]` 항목은 사용자 답을 받기 전까지 구현하지 않는다.

## 작업 방식

1. `PROGRESS.md`에서 다음 작업을 확인하고 범위를 작게 잡는다(한 번에 한 기능).
2. 구현 전에 짧게 제시한다: 요구사항 해석, 바뀌는 파일·테이블, 데이터 흐름, 예외 상황, 테스트 케이스.
   DB 스키마 변경·새 라이브러리·구조 변경·명세와 다른 설계는 사용자 승인 후 진행한다.
3. 테스트를 먼저 또는 함께 작성 → 구현 → 빌드·테스트를 실제로 실행해 확인한다.
4. 끝나면 실행한 명령과 결과를 요약하고, 확인하지 못한 부분(예: 클라우드에서 iOS 빌드 불가)은 그대로 밝힌다.
   실행·테스트로 확인하지 않은 것은 "완료"라고 하지 않는다.
5. 중요한 결정은 `docs/adr/NNNN-제목.md`로 남긴다. `PROGRESS.md` 갱신 방법은 그 파일 맨 위 규칙을 따른다.
6. 커밋·푸시는 사용자 또는 프로젝트 지침이 요청할 때만. 메시지 형식: `feat(ledger): 거래 등록 화면`, `test(recurring): 월말 보정`.

## 명령어

> Phase 1(2026-12-16)에 macOS에서 실제로 실행해 확인했다.

```bash
./gradlew :androidApp:assembleDebug        # Android 디버그 빌드
./gradlew :shared:testAndroidHostTest      # 공통 + Android(JVM 호스트) 테스트 — Linux·CI에서도 동작
./gradlew :shared:iosSimulatorArm64Test    # 공통 + iOS 시뮬레이터 테스트 (macOS에서만)
./gradlew :shared:allTests                 # 위 둘 다 (macOS)
```

iOS 빌드(CLI): `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build`
iOS 실행: Xcode에서 `iosApp/iosApp.xcodeproj`를 열어 `iosApp` 스킴 실행, 또는 Android Studio의 iOS 실행 구성.
iOS 빌드·테스트는 macOS + Xcode가 있어야 한다. 클라우드 환경에서는 공통·Android 쪽(`testAndroidHostTest`, `assembleDebug`)만 검증한다.
DAO 테스트는 `commonTest`에 쓰고 `testing/inMemoryDatabaseBuilder()`·`createTestDatabase()`를 쓴다(ADR-0002).

## 구조

```
androidApp/   Android 진입점만 (Application, MainActivity, Koin 시작)
iosApp/       iOS 진입점 (SwiftUI → Compose MainViewController)
shared/       KMP 라이브러리 (com.android.kotlin.multiplatform.library)
  schemas/                                Room 스키마 JSON (커밋 대상)
  src/commonMain/kotlin/
    core/      database, network, designsystem, navigation, model, datetime, util
    feature/   ledger, asset, savings, card, catalog, recurring, statistics, search, settings
               └ data/(local, remote, mapper, repository)
                 domain/(model, repository, service, usecase)
                 presentation/(화면별 패키지, component)
    di/
  src/commonMain/composeResources/files/  앱 내장 manifest.json, cards.json
  src/commonTest/                         엔진·UseCase 단위 테스트
  src/androidMain/, src/iosMain/          플랫폼 구현 (DB 경로, HTTP 엔진, 파일 공유 등)
docs/         PROJECT_SPEC, ARCHITECTURE, DATABASE, ACCOUNTING_RULES, CARD_CATALOG,
              CARD_PERFORMANCE, RECURRING_TRANSACTION, TEST_STRATEGY, adr/
```

## 아키텍처 규칙

- 의존 방향: presentation → domain ← data. domain은 data·presentation·Room·Ktor·Compose를 import하지 않는다.
- Room Entity와 네트워크 DTO는 data 계층에만 둔다. domain 모델과는 mapper로 변환한다.
- ViewModel은 UseCase만 호출한다(DAO 직접 접근 금지). 상태는 `StateFlow<XxxUiState>`, 입력은 `onEvent(XxxUiEvent)`.
- 금융 계산은 domain의 순수 함수(엔진)에서만 한다. ViewModel·Composable에 계산 로직을 두지 않는다.
- 4개 엔진(Asset Accounting, Recurring Transaction, Card Catalog, Card Performance)은 UI·DB 없이 테스트할 수 있어야 한다.
- commonMain에서 플랫폼 API를 직접 쓰지 않는다. 플랫폼 기능은 인터페이스로 정의하고 androidMain·iosMain 구현을 Koin으로 주입한다. `expect/actual`은 꼭 필요할 때만.
- Gradle 모듈을 새로 만들지 않는다(사용자 합의 시 예외). Feature는 패키지로 나눈다.
- Feature 간에는 domain 인터페이스로만 의존한다. 공통 금융 모델·엔진은 `core/model` 또는 해당 feature의 domain에 두고 재사용한다.

## 금융 데이터 불변식 (위반 금지)

- 금액은 `Long`(원 단위 정수). 금액·이율 계산에 `Float`/`Double`을 쓰지 않는다. 비율은 basis point `Int`(100bp = 1%).
- 거래 금액은 항상 양수이고 방향은 거래 유형이 정한다. 잔액 보정만 `direction`(INCREASE/DECREASE)을 쓴다.
- 자산 잔액·통계·카드 실적에는 **확정 거래만** 반영한다. 예정 거래는 따로 표시하고 따로 합산한다.
- 계좌 간 이체·적금 납입·카드 대금 상환은 소비 지출도 수입도 아니다. 적금 납입은 저축 통계에만 들어간다.
- 신용카드 사용 = 지출 + 카드 부채 증가. 카드 대금 출금 = 계좌 감소 + 카드 부채 감소(지출 아님).
- 체크카드 지출은 저장 시점의 연결 계좌 ID를 거래에 함께 저장한다(나중에 연결 계좌를 바꿔도 과거 잔액 불변).
- 환불은 `originalTransactionId`로 원거래에 연결하고, 환불 합계는 원거래 금액을 넘을 수 없다.
- 잔액·카드 부채·실적 합계는 원본 거래에서 계산한다. 누적값을 저장해 증감시키지 않는다(캐시는 허용, 원본이 바뀌면 무효화).
- 여러 행을 바꾸는 작업은 하나의 DB 트랜잭션으로 처리한다. 예정 거래 확정과 실제 거래 생성은 반드시 원자적으로.
- 반복 규칙을 바꿔도 이미 확정된 거래는 바꾸지 않는다. `UNIQUE(rule_id, occurrence_index)`로 중복 생성을 막는다.
- 계좌·카테고리·카드는 삭제하지 않고 비활성화한다. 과거 거래는 보존한다.
- 규칙이 불명확하면 추측하지 말고 `docs/ACCOUNTING_RULES.md`에 질문을 남기고 사용자에게 묻는다.

## 데이터베이스 (Room 3)

- `androidx.room3` + `BundledSQLiteDriver`. DAO 함수는 `suspend` 또는 `Flow` 반환.
- ID: UUID 문자열(TEXT). `LocalDate`: ISO-8601 TEXT. `Instant`: epoch millis INTEGER. `createdAt`과 `updatedAt`을 분리한다.
- FK·UNIQUE·Index를 명시한다(날짜, account_id, card_id, rule_id 등 자주 조회하는 열).
- 스키마 변경 = version 증가 + Migration + 마이그레이션 테스트 + `shared/schemas/` 커밋. 파괴적 마이그레이션은 금지.
- 사용자 금융 데이터와 카드 상품 데이터는 테이블을 분리한다. 카탈로그 갱신은 사용자 데이터를 건드리지 않는다.

## 코드 스타일

- 불변 `data class`, `sealed interface`(상태·결과·거래 유형), `when` 완전성 검사를 활용한다.
- 예상 가능한 실패는 예외 대신 결과 타입(`sealed interface XxxResult`)으로 반환한다.
- 사용자에게 보이는 문자열은 Compose 리소스(한국어)에 둔다. 하드코딩하지 않는다.
- 공개 엔진 함수에는 KDoc으로 입력·출력·불변식을 적는다.
- 현재 시각·날짜는 주입받은 `Clock`과 `TimeZone`으로 구한다(테스트에서 고정 가능하게). `Clock.System`은 DI 설정에서만.
- 금액 표시는 공통 `MoneyFormatter`만 사용한다(플랫폼 NumberFormat 사용 금지).

## 테스트

- 엔진과 UseCase는 `commonTest`에 단위 테스트를 반드시 둔다. 기준은 명세 17장 체크리스트.
- 테스트 함수 이름은 영어 camelCase(예: `transferKeepsTotalAssets`). 공백이 들어간 백틱 이름은 플랫폼 제약이 있어 쓰지 않는다.
- 경계값을 꼭 넣는다: 31일 → 2월 말일, 윤년 2/29, 실적 구간 경계, 부분 환불, 중복 생성·중복 확정.
- DAO 테스트 방식은 Phase 1에서 정하고 `PROGRESS.md`에 기록한다.

## 하지 말 것

- 명세 1.4 제외 기능(AI 소비 분석, 예상 잔액, 절약 코칭, 저축 목표, 공동 가계부, 커뮤니티, 마이데이터, 실거래 자동 수집, 서버·회원가입)을 추가하거나 제안하지 않는다.
- 카드 혜택·실적 조건, 금리, 세율 같은 금융 데이터를 추측해서 쓰지 않는다. 예시 데이터는 `sample-` ID와 "가상 상품" 표기를 붙인다.
- 사용자 합의 없이 구조를 바꾸거나 라이브러리를 추가하지 않는다. 추가가 필요하면 목적·대안을 설명하고 ADR을 남긴다. 알파·베타 버전은 쓰지 않는다.
- 존재를 확인하지 않은 API를 쓰지 않는다. 최신 사용법은 공식 문서로 확인한다.
- 카드 번호 전체·CVC·계좌 비밀번호 같은 민감 정보 입력 필드를 만들지 않는다. 사용자 데이터를 외부로 보내는 코드를 넣지 않는다.
- Room·KSP 생성 코드를 고치지 않는다. `local.properties`, 키스토어, 인증서, 비밀값을 커밋하지 않는다.
- 앱 이름·스토어 문구·리소스에 "위플"을 쓰지 않는다(UX 참고 대상일 뿐).

## 개인 설정

개인 메모나 로컬 경로는 `CLAUDE.local.md`(gitignore 대상)에 둔다.
