# PROGRESS.md

> **갱신 규칙**
> - 작업 단위가 끝날 때마다 갱신한다. Claude Code 프로젝트 스레드로 작업할 때는 PR을 머지한 뒤 별도로 갱신한다(동시 PR 충돌 방지).
> - 체크 표시는 실제로 실행·테스트로 확인한 것만 한다. 날짜는 YYYY-MM-DD.
> - 세션 로그는 최신 항목을 위에 쓴다. 오래된 로그는 Phase가 끝날 때 한 줄 요약으로 줄인다.

---

## 현재 상태

- **단계**: Phase 3~9 코드 머지 완료 → 화면·실기기 확인과 스토어 준비(사용자) 남음
- **최근 갱신**: 2026-12-17
- **다음 작업**
  1. (맥·기기) 화면 확인: 백업 내보내기·복구, 거래 CSV, 통계·검색, 카드·카탈로그 검색, 예적금, 정기관리, 다크 모드, 큰 글씨(8.5)
  2. (사용자) iPhone 실기기 Room 확인(1.9 b, `TEAM_ID` 필요), 두 플랫폼 실기기 테스트(9.3)
  3. (사용자) `docs/store/` 초안의 `[ ]` 칸 채우기, 개인정보처리방침 게시 위치, 스토어 계정·테스터(T2)

## Phase 현황

| Phase | 내용 | 상태 | 완료일 |
|---|---|---|---|
| 0 | 명세 분석·계획 문서 | 완료 | 2026-12-16 |
| 1 | 초기 설정 + 기술 검증 | 완료 (실기기 1건 남음) | 2026-12-16 |
| 2 | 핵심 금융 도메인 | 완료 | 2026-12-16 |
| 3 | 기본 가계부 UI | 코드 머지(실기기 확인 남음) | |
| 4 | 반복 거래 + 정기관리 | 코드 머지(화면 확인 남음) | |
| 5 | 카드 관리 + 실적 엔진 | 코드 머지(#22~#27, 화면 확인 남음) | |
| 6 | 카드 카탈로그 | 코드 머지(#28~#31, 화면 확인·카탈로그 저장소 6.1 남음) | |
| 7 | 예적금 | 코드 머지(#32~#35, 화면 확인 남음) | |
| 8 | 통계·검색·통합 | 코드 머지(#37~#41, 화면·큰 글씨 확인 남음) | |
| 9 | 안정화·출시 | 9.1·9.2·`PrivacyInfo` 머지(#43~#47), 실기기·스토어 남음 | |
| T1 | (병렬) 카드 데이터 구축 | 대기 | |
| T2 | (병렬) 스토어 준비 | 문서 초안(#47), 계정·테스터 대기(사용자) | |

## Phase 9 체크리스트

- [x] 9.1 백업·복구: JSON(형식·스키마·앱 버전), 검증 후 한 트랜잭션 전체 교체, FK 위반 시 롤백, 카탈로그 제외 → ADR-0011 (#43). 설정 화면 내보내기·가져오기, 거래 CSV(BOM, 수식 방지), 플랫폼 파일 선택(`DocumentPicker`) (#44)
- [x] 9.2 성능 점검(거래 1만 건, 맥 JVM): 달력 11ms, 자산 51ms, 월 통계 20ms, 연 통계 57ms, 검색 66ms, 백업 131ms, 복구 217ms — 인덱스 추가 불필요 (#45). 마이그레이션 테스트는 각 스키마 PR에 포함, iOS 문자열 포맷 수정(#46)
- [ ] 9.3 실기기(두 플랫폼), 다크 모드, OS 백업 복원 — 미확인(사용자 기기)
- [ ] 9.4 스토어 준비 — `PrivacyInfo.xcprivacy`(앱 번들 포함 확인), `docs/store/` 개인정보처리방침·스토어 문구 초안 (#47). 게시·스크린샷·데이터 보안 양식은 사용자
- [ ] 9.5 비공개 테스트·심사 — 사용자 계정 필요

**확인**
- CI(Linux) `:shared:testAndroidHostTest`·`:androidApp:assembleDebug` 통과(#43~#47)
- 맥: `:shared:iosSimulatorArm64Test` 349개 실패 0(#46), `xcodebuild` 성공(main, #44, #47), `plutil -lint` 통과
- 미확인: 실제 파일 저장·복구 화면, iOS에서 1만 건 성능 테스트

## Phase 8 체크리스트

- [x] 8.1 월간·연간 통계 — 정의는 ACCOUNTING_RULES 6.1 (#37, #38)
- [x] 8.2 Canvas 도넛·막대 차트 (#38)
- [x] 8.3 거래 검색·필터 (#39)
- [x] 8.4 연동 시나리오 15.1~15.3 통합 테스트(Koin + 인메모리 DB) (#41). 정기 거래 카드 결제 보완 (#40)
- [ ] 8.5 큰 글씨 대응 — 미확인(맥)
- [ ] 8.6 테스터 모집 — 사용자(T2)

## Phase 7 체크리스트

- [x] 7.1 `savings_product` — DB v6, `6.json` (#33), 목록·등록 화면 (#35)
- [x] 7.2 납입 = 반복 이체 규칙 자동 생성, 회차·누적 원금·다음 납입일 (#32, #34)
- [x] 7.3 예상 이자(단리·월복리, 세전·세후 15.4%, 10원 미만 버림, "참고용") → ADR-0010 (#32)
- [x] 7.4 만기(원금 이체 + 이자 실제 금액 확정), 중도 해지 (#34, #35)
- [x] 7.5 테스트 (#32, #34)

## Phase 6 체크리스트

- [ ] 6.1 카탈로그 저장소 — 보류(공개 저장소 필요, 배포 URL은 설정값으로 비움)
- [x] 6.2 파서·검증기·SHA-256, 내장 JSON 적재, manifest 확인(24시간·수동), 원자적 갱신, revision 보존 — DB v5, `5.json` (#28~#30)
- [x] 6.3 로컬 검색 (#31)
- [x] 6.4 상품 검색 등록 플로우 (#31)
- [x] 6.5 명세 17.4 테스트 → ADR-0007 (#28~#30)
- 내장 JSON에는 `sample-` 가상 상품만 있음. 실제 카드 데이터는 T1(사용자)

## Phase 5 체크리스트

- [x] 5.1 `user_card`, 실적 정책·구간·보정 테이블 — DB v4, `MIGRATION_3_4`, `4.json`, ADR-0009 (#23)
- [x] 5.2 직접 등록, 결제일·출금 계좌·이용기간(`BillingCycle`) (#24, #25)
- [x] 5.3 카드 부채, 카드 대금 상환, 예상 청구 금액(C9) (#24, #26)
- [x] 5.4 Card Performance Engine: 인정·제외·미확인, 환불 반영(`RefundMonthRule`), 구간, 예정 실적, 전월·이번 달 (#22)
- [x] 5.5 거래 입력 카드 선택·실적 태그·수동 포함/제외 (#27)
- [x] 5.6 카드 목록·상세 화면 (#25, #26)
- [x] 5.7 명세 17.3 테스트 (#22, #24)

**완료 기준**
- [x] 17.3 통과 — 맥 `:shared:allTests`(phase5/card-input): iOS 시뮬레이터 271개·JVM 270개 실패 0
- [x] 명세 9.6 예시 수치 재현 — `CardPerformanceEngineTest`
- [ ] 화면 확인·`xcodebuild` iOS 앱 빌드 — 미확인(맥)

## Phase 4 체크리스트

- [x] 4.1 `recurring_rule`, `scheduled_transaction` 스키마 — DB v3, `MIGRATION_2_3`, `3.json` (#18)
- [x] 4.2 Recurring Transaction Engine: 매일·매주·매월·매년, N 간격, 월말·윤년, 시작·종료일 (#17)
- [x] 4.3 예정 거래 실체화·확정·건너뛰기·회차 수정, 규칙 분할(C8), 일시정지·종료·해지 → ADR-0005 (#19)
- [x] 4.4 자동 확정(옵트인), 변동 금액 수동 확정, 앱 시작 시 따라잡기 (#19, #21)
- [x] 4.5 정기관리 탭: 정기 수입·고정 지출·구독(월·연 환산)·자동이체, 등록·수정 화면 (#20)
- [x] 4.3 달력에 예정 거래 표시, 확정·건너뛰기 (#21)
- [x] 4.6 명세 17.2 테스트 (#17, #19)

**완료 기준**
- [x] 17.2 테스트 통과 — CI(Linux) `:shared:testAndroidHostTest` 통과(#17~#21)
- [ ] 미래 달력에 예정 거래 표시, 확정 시 자산·통계 반영 — 코드·테스트는 있음, 화면은 미확인(맥)

## Phase 3 체크리스트

- [x] 3.1 달력: 월 이동, 날짜별 수입·지출·저축 합계, 오늘 표시 (#14)
- [x] 3.2 일별 내역, 전체 내역 — Paging 대신 월 단위 로딩 (#14)
- [x] 3.3 거래 입력: 유형 탭, 자체 숫자 키패드, 최근 카테고리·결제수단, 복사 (#13)
- [x] 3.4 카테고리 관리: 추가·수정·비활성화·정렬 (#15)
- [x] 3.5 자산 목록·상세: 계좌별 내역, 이체, 잔액 보정 (#12, #16)
- [x] 3.6 월 시작일 설정(`app_settings.month_start_day`), 빈 상태·오류 상태 (#14, #16)

**완료 기준**
- [ ] 두 플랫폼 실기기에서 거래 입력 → 달력·자산 즉시 반영 — 미확인(맥)
- [ ] 지출 입력 기본 흐름 3단계 이내 — 화면 미확인(맥)
- CI(Linux) `:shared:testAndroidHostTest`·`:androidApp:assembleDebug` 통과. iOS 잡은 PR에서 건너뛰어 iOS 컴파일은 미확인

## Phase 2 체크리스트

- [x] 2.1 `docs/ACCOUNTING_RULES.md` — 사용자 확인(Q1~Q6 추천안) (#8)
- [x] 2.2 도메인 모델: `Transaction`(sealed 6종), `PaymentMethod`, `Account`, `Category`, `CardRef`, 검증 결과 타입 (#9)
- [x] 2.3 Asset Accounting Engine: `assetEffectsOf`, 기준일 잔액, 전체 자산, 카드 부채, 순자산, 보정 차액 (#9)
- [x] 2.4 DB 버전 2(`account`, `category`, `ledger_transaction`) + `MIGRATION_1_2`, Repository, `TransactionRunner`, 저장·삭제 UseCase (#10)
- [x] 2.5 기본 카테고리 시드(지출 14·수입 5, 고정 ID, 문자열 리소스) (#10)
- [x] 2.6 테스트(명세 17.1, 카드 실적 제외) → ADR-0004 (#9, #10)

**완료 기준**
- [x] 17.1 테스트(카드 제외) 통과 — `:shared:allTests` JVM 72개·iOS 73개(맥), CI(Linux) 통과
- [x] ACCOUNTING_RULES 합의 완료(2026-12-16)

## Phase 1 체크리스트

- [x] 1.0 결정 확정: 머니북 / `io.github.chsssssss.moneybook` / minSdk 26 / iOS 16.0 (CMP 1.13 최소 iOS 14 이상 확인)
- [x] 1.1 개발 환경 확인: macOS 26.6.2(Apple Silicon), Xcode 27.0, Android Studio 2026.1.3, Android SDK 36·37, iOS 27 시뮬레이터
- [x] 1.2 프로젝트 생성: androidApp / shared / iosApp 구조, 패키지 골격, Git, `.gitignore` (#3)
- [x] 1.3 버전 카탈로그 확정 → ADR-0001 (#3)
- [x] 1.4 Room 3 설정, `app_settings` 테이블 → ADR-0002, 0006, 0008 (#4)
- [x] 1.5 Koin 설정 (#4)
- [x] 1.6 내비게이션: 하단 탭 5개 + 상단 검색·설정 → ADR-0003 (#5)
- [x] 1.7 디자인 시스템: 테마, 의미 색상, `MoneyFormatter`, `AmountText` (#5)
- [x] 1.8 테스트 환경, DAO 테스트 방식 결정 (#4)
- [ ] 1.9 기술 검증 스파이크 — (b) 실기기만 남음 (아래 표)
- [x] 1.10 CI (GitHub Actions) (#6)
- [x] 1.11 문서: README, ARCHITECTURE, ADR, CLAUDE.md 명령어 절 (#6)
- [x] 1.12 GitHub push → Claude Code 프로젝트 생성·지침 설정

**완료 기준**
- [x] 두 플랫폼 실행 + 5개 탭 + 다크 모드 — Android 에뮬레이터(API 36.1), iOS 시뮬레이터(iPhone 17, iOS 27.0)
- [x] `app_settings` 쓰기 → 앱 재시작 → 읽기 — 두 플랫폼에서 테마 설정이 재실행 후 유지
- [x] 테스트 명령 통과(`:shared:allTests` JVM 20개·iOS 20개), CI(Linux) 통과(#6)
- [x] 스파이크 결과·확정 버전 기록(이 문서)

## 기술 검증 결과 (Phase 1.9)

| 항목 | 결과 | 메모 |
|---|---|---|
| (a) iOS 한글 입력 — 기본 입력 | 통과(시뮬레이터) | 조합(ㄱ+ㅏ+ㅂ+ㅏ+ㅇ → 가방), 백스페이스 자모 단위(가방 → 가바), 중간 커서 삽입(가바 → 가니바) 정상. 예측 후보가 한 번 엉뚱하게 표시됨, 첫 탭에 포커스가 안 잡힌 적 있음 |
| (a) iOS 한글 입력 — 네이티브 입력(`usingNativeTextInput`) | 통과(시뮬레이터) | 위 세 항목 동일하게 정상, 예측 후보도 정확. 단 `@ExperimentalComposeUiApi` |
| (a) 결론 | **기본 입력 사용** | 차이가 실사용에 영향을 줄 정도가 아니고, 네이티브 입력은 실험 API라 알파·베타 금지 원칙에 걸림. 금액은 자체 키패드(Phase 3.3). 메모 등 긴 텍스트에서 문제가 보이면 Phase 3에서 실기기로 재검토. 붙여넣기·선택 메뉴는 미확인 |
| (b) Room 3 iOS 실기기 | 미검증 | 시뮬레이터에서는 쓰기·재시작·읽기 통과. 실기기는 Apple 팀 ID 설정 후 사용자 확인 필요 |
| (c) 내장 JSON 읽기 (composeResources/files) | 통과 | `Res.readBytes("files/...")` + kotlinx.serialization 파싱: Android 앱 실행, iOS 시뮬레이터 테스트에서 확인. Android 호스트(JVM) 테스트에서는 Context가 없어 읽을 수 없음 → 카탈로그 파서 테스트는 문자열 입력으로 작성 |
| (d) 내비게이션 선택 | **Navigation 3** | CMP용 `navigation3-ui` 1.2.0 정식 버전 확인 → ADR-0003 |
| DAO 테스트 방식 | **commonTest + JVM 호스트·iOS 시뮬레이터** | `androidHostTest`에 `sqlite-bundled-jvm` 추가. JVM 타깃 추가·계측 테스트는 쓰지 않음 → ADR-0002 |

## 확정 버전 (Phase 1.3)

| 항목 | 버전 | 확인일 |
|---|---|---|
| Kotlin | 2.5.0 | 2026-12-16 |
| Compose Multiplatform / Material3 | 1.13.0 / 1.13.0 | 2026-12-16 |
| AGP / Gradle | 9.3.3 (Android Studio 2026.1.3 지원 한도) / 9.9.3 | 2026-12-16 |
| KSP | 2.3.15 | 2026-12-16 |
| Room 3 / sqlite-bundled | 3.0.3 / 2.7.1 | 2026-12-16 |
| Koin | 4.2.2 | 2026-12-16 |
| Ktor | 3.6.2 (Phase 6에서 사용) | 2026-12-16 |
| kotlinx-serialization / datetime / coroutines | 1.13.0 / 0.8.0 / 1.11.0 | 2026-12-16 |
| lifecycle (JetBrains) | 2.11.0 | 2026-12-16 |
| Navigation 3 | 1.2.0 | 2026-12-16 |
| Xcode / iOS 최소 버전 | 27.0 / 16.0 | 2026-12-16 |
| Android compileSdk / targetSdk / minSdk | 37.1 / 37 / 26 | 2026-12-16 |

## 결정 로그

| 날짜 | 결정 | 근거 | 상태 |
|---|---|---|---|
| 2026-12-17 | 백업·복구: JSON 형식 1, 같은 DB 버전만 복구, 전체 교체·롤백, 카탈로그 제외 | ADR-0011, 사용자 승인 | 확정 |
| 2026-12-17 | 통계: 정기 지출 = 반복 규칙 확정 지출, 구독 = SUBSCRIPTION, 환불은 원거래 묶음, 전월 대비 bp 버림 | ACCOUNTING_RULES 6.1, 사용자 승인 | 확정 |
| 2026-12-17 | 예적금: DB v6, 과세 15.4%(소득세 14% + 지방소득세), 각 10원 미만 버림, 꽉 찬 개월 수 | ADR-0010, 사용자 승인 | 확정 |
| 2026-12-17 | 카탈로그: DB v5(상품·revision·메타데이터), 혜택·실적은 JSON TEXT | ADR-0007, 사용자 승인 | 확정 |
| 2026-12-17 | 카드 실적: 다른 달 환불은 카드별로 반영 달 선택(기본 원거래 달), 목표 = 다음 구간 | ACCOUNTING_RULES 5.4, #22 | 추천안 적용(사용자 확인 대기) |
| 2026-12-17 | DB v4: 카드·실적 정책 테이블, 거래·반복 규칙 card_id FK | ADR-0009, 사용자 승인 | 확정 |
| 2026-12-17 | 구독 환산: 연 = 오늘부터 1년 실제 회차 × 금액, 월 = 연 ÷ 12 반올림 | 사용자 결정, #20 | 확정 |
| 2026-12-16 | 반복 거래: 예정 거래 실체화 + 회차 번호 + 규칙 분할(C8), 기준일 = 시작일, 알림 칸 없음 | ADR-0005, DB v3 | 확정 |
| 2026-12-16 | 전체 내역은 Paging 대신 월 단위 로딩 | 새 라이브러리 없이 구현 | 확정 |
| 2026-12-16 | 회계 규칙 Q1~Q6: 월 시작일 1~28·시작 달 이름, 환불은 원 결제수단으로만, 환불은 지출만, 미래 날짜 확정 거래 허용(그날부터 잔액 반영), 저축성 = 예금·적금 3종, 비활성 계좌도 자산 합계 포함 | ACCOUNTING_RULES 7장 | 확정 |
| 2026-12-16 | 단일 `ledger_transaction` + 결제수단 스냅샷 + 효과 함수, FK RESTRICT, card_id FK는 Phase 5 | ADR-0004 | 확정 |
| 2026-12-16 | Room 마이그레이션은 수동 `Migration` + SQL 테스트(commonTest) + Room 검증 테스트(iosTest) | ADR-0004 | 확정 |
| 2026-12-16 | iOS 텍스트 입력은 CMP 기본 입력 사용(네이티브 입력 opt-in 안 함) | 1.9 (a), 실험 API 회피 | 확정 |
| 2026-12-16 | Navigation 3 채택 | PLAN D9, ADR-0003 | 확정 |
| 2026-12-16 | DAO 테스트: commonTest + JVM 호스트(`sqlite-bundled-jvm`)·iOS 시뮬레이터 | ADR-0002 | 확정 |
| 2026-12-16 | AGP 9.3.3 고정(최신 9.5.3은 Android Studio 업데이트 후) | ADR-0001 | 확정 |
| 2026-12-16 | 프로젝트 구조 androidApp / shared / iosApp (AGP 9 대응) | PLAN C2 | 확정 |
| 2026-12-16 | 개발은 Claude Code 프로젝트(코디네이터 + 스레드)로 진행, iOS·빌드 확인은 맥 스레드 | PLAN 9장 | 확정 |
| 2026-12-16 | Room 3 채택 | PLAN D2 | 확정 |
| 2026-12-16 | DataStore 제외, 설정은 Room 테이블 | PLAN D3 | 확정 |
| 2026-12-16 | Phase 순서: 반복 거래 → 카드 → 카탈로그 | PLAN D4 | 확정 |
| 2026-12-16 | 저축 = 저축성 계좌 이체 입금 합계, 환불 = 환불일 기준 차감 | PLAN D5 | 확정 |

## 열린 이슈·블로커

- iPhone 실기기 Room 확인 → Phase 1.9 (b), 사용자 기기 필요
- Android: 앱 테마가 다크이고 시스템이 라이트일 때 상태바 아이콘이 어둡게 남음(`enableEdgeToEdge`가 시스템 설정을 따름) → Phase 3에서 수정
- Android Studio를 업데이트하면 AGP 9.5.x로 올릴지 검토(ADR-0001)
- 카드 데이터: 대상 카드 목록과 공식 상품설명서 확보 필요 → 병렬 트랙 T1
- 스토어 문서 초안(`docs/store/`)의 `[ ]` 칸(개발자·연락처·날짜·게시 위치) → 사용자
- Google Play 개발자 계정 생성일 확인 필요(2023-11-13 이후 개인 계정이면 12명 × 14일 비공개 테스트) → T2

## 세션 로그

### 2026-12-17 (Phase 6~9 머지)
- 맥에서 `5.json`·`6.json` 생성·커밋 → Phase 6(#29~#31)·7(#32~#35)·8(#37~#41) squash 머지
- Phase 9: 백업 엔진(#43), 백업·CSV 화면(#44), 1만 건 성능(#45), iOS 테스트 수정(#46), 스토어 준비(#47)
- 맥: `iosSimulatorArm64Test` 349개 통과, `xcodebuild` 성공, `PrivacyInfo.xcprivacy` 번들 포함 확인
- 미확인: 모든 새 화면, 실기기, 다크 모드·큰 글씨

### 2026-12-17 (Phase 5 머지)
- `4.json`을 맥에서 생성·커밋(#23) → #23~#27 squash 머지. 맥 `:shared:allTests` 통과(iOS 271·JVM 270)
- Phase 8 PR(#37~#41) 작성, CI(Linux) 통과. 정기 거래 카드 결제 누락분 보완(#40)
- 미확인: 화면, `xcodebuild` iOS 앱 빌드

### 2026-12-17 (Phase 4 머지)
- `3.json`을 맥에서 생성·커밋(#18) → #18~#21 squash 머지. 클라우드는 dl.google.com 차단으로 Room KSP 실행 불가
- Phase 5~7 PR은 CI 통과 상태로 스키마 JSON(4~6, 맥) 대기
- 미확인: 화면, iOS 빌드·테스트

### 2026-12-16 (Phase 3)
- 자산 계좌 (#12), 거래 입력·숫자 키패드 (#13), 달력·내역·월 시작일 (#14), 카테고리 (#15), 계좌 상세·이체·보정 (#16)
- 확인: CI(Linux) 통과. 미확인: 실기기·iOS

### 2026-12-16 (Phase 2)
- 회계 규칙 문서 확정 (#8), 도메인 모델·자산 엔진 (#9), DB v2·UseCase·카테고리 시드·ADR-0004 (#10)
- 클라우드에는 Android SDK가 없어 Room 빌드·전체 테스트는 맥에서 실행: `./gradlew :shared:allTests :androidApp:assembleDebug` (JVM 72·iOS 73 통과), `schemas/2.json` 생성
- 미확인: 앱 실행 화면(UI 변경 없음), xcodebuild 앱 빌드

### 2026-12-16 (Phase 1)
- KMP 마법사 결과를 저장소 구조로 정리, 식별자·최소 버전 적용, 버전 카탈로그 확정 (#3)
- Room 3 + `app_settings`, Koin, DAO 테스트 환경 (#4)
- Navigation 3 탭 5개 + 탭별 백스택, 디자인 시스템, 설정(테마) 화면 (#5)
- CI(PR: Linux, main: + macOS iOS), README·ARCHITECTURE·CLAUDE.md 명령어 (#6)
- 스파이크: iOS 한글 입력 비교(시뮬레이터), 내장 JSON 읽기, 내비게이션 선택. 비교 화면은 `spike/ios-korean-input` 브랜치(머지 안 함)
- 확인 명령: `./gradlew :shared:allTests :androidApp:assembleDebug`, `xcodebuild ... -sdk iphonesimulator build`, Android 에뮬레이터·iOS 시뮬레이터 수동 확인

### 2026-12-16 (Phase 0)
- 명세 분석, 기술 스택 최신 상태 확인(Room 3, AGP 9, CMP 1.12, Navigation 3), 스토어 정책 확인(Google Play target API 36·비공개 테스트, App Store Xcode 26·개인정보 매니페스트)
- `PLAN.md`, `CLAUDE.md`, `PROGRESS.md` 작성
