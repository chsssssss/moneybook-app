# PROGRESS.md

> **갱신 규칙**
> - 작업 단위가 끝날 때마다 갱신한다. Claude Code 프로젝트 스레드로 작업할 때는 PR을 머지한 뒤 별도로 갱신한다(동시 PR 충돌 방지).
> - 체크 표시는 실제로 실행·테스트로 확인한 것만 한다. 날짜는 YYYY-MM-DD.
> - 세션 로그는 최신 항목을 위에 쓴다. 오래된 로그는 Phase가 끝날 때 한 줄 요약으로 줄인다.

---

## 현재 상태

- **단계**: Phase 0(명세 분석·계획) 완료 → Phase 1 착수 전
- **최근 갱신**: 2026-12-16
- **다음 작업**
  1. `PLAN.md` 8장 결정 사항 답변 (D1 앱 이름·식별자, D2 Room 3, D3 DataStore 제외, D4 Phase 순서, D5 통계 기준)
  2. 개발 환경 확인 (Phase 1.1)
  3. 프로젝트 생성 (Phase 1.2) → GitHub push → Claude Code 프로젝트 설정 (Phase 1.12)

## Phase 현황

| Phase | 내용 | 상태 | 완료일 |
|---|---|---|---|
| 0 | 명세 분석·계획 문서 | 완료 | 2026-12-16 |
| 1 | 초기 설정 + 기술 검증 | 대기 | |
| 2 | 핵심 금융 도메인 | 대기 | |
| 3 | 기본 가계부 UI | 대기 | |
| 4 | 반복 거래 + 정기관리 | 대기 | |
| 5 | 카드 관리 + 실적 엔진 | 대기 | |
| 6 | 카드 카탈로그 | 대기 | |
| 7 | 예적금 | 대기 | |
| 8 | 통계·검색·통합 | 대기 | |
| 9 | 안정화·출시 | 대기 | |
| T1 | (병렬) 카드 데이터 구축 | 대기 | |
| T2 | (병렬) 스토어 준비 | 대기 | |

> Phase 순서는 D4가 확정되면 이 표에 반영한다. (제안: 반복 거래 → 카드 → 카탈로그)

## Phase 1 체크리스트

- [ ] 1.0 결정 확정: 앱 이름(가칭), applicationId, Bundle ID, minSdk, iOS 최소 버전
- [ ] 1.1 개발 환경 확인: Xcode 26.x, Android Studio + KMP 플러그인, Android SDK 36, iOS 시뮬레이터
- [ ] 1.2 프로젝트 생성: androidApp / shared / iosApp 구조, 패키지 골격, Git, `.gitignore`
- [ ] 1.3 버전 카탈로그 확정 → ADR-0001
- [ ] 1.4 Room 3 설정, `app_settings` 테이블 → ADR-0002, 0006, 0008
- [ ] 1.5 Koin 설정
- [ ] 1.6 내비게이션: 하단 탭 5개 + 상단 검색·설정 → ADR-0003
- [ ] 1.7 디자인 시스템: 테마, 의미 색상, `MoneyFormatter`, `AmountText`
- [ ] 1.8 테스트 환경, DAO 테스트 방식 결정
- [ ] 1.9 기술 검증 스파이크 (아래 표)
- [ ] 1.10 CI (GitHub Actions)
- [ ] 1.11 문서: README, ARCHITECTURE, ADR, CLAUDE.md 명령어 절
- [ ] 1.12 GitHub push → Claude Code 프로젝트 생성·지침 설정

**완료 기준**: 두 플랫폼 실행 + 5개 탭 + 다크 모드 / `app_settings` 쓰기·재시작·읽기 확인 / 테스트·CI 통과 / 스파이크 결과·확정 버전 기록

## 기술 검증 결과 (Phase 1.9)

| 항목 | 결과 | 메모 |
|---|---|---|
| (a) iOS 한글 입력 — 기본 입력 | 미검증 | 조합, 백스페이스, 커서 이동, 붙여넣기 |
| (a) iOS 한글 입력 — CMP 네이티브 텍스트 입력(opt-in) | 미검증 | |
| (b) Room 3 iOS 실기기 | 미검증 | |
| (c) 내장 JSON 읽기 (composeResources/files) | 미검증 | |
| (d) 내비게이션 선택 | 미검증 | CMP용 Navigation 3 안정판 여부 |
| DAO 테스트 방식 | 미정 | JVM 타깃 / iOS 시뮬레이터 / Android 계측 |

## 확정 버전 (Phase 1.3에서 기입)

| 항목 | 버전 | 확인일 |
|---|---|---|
| Kotlin | | |
| Compose Multiplatform | | |
| AGP | | |
| KSP | | |
| Room 3 / sqlite-bundled | | |
| Koin | | |
| Ktor | | |
| kotlinx-serialization / datetime / coroutines | | |
| lifecycle-viewmodel (JetBrains) | | |
| Navigation | | |
| Xcode / iOS 최소 버전 | | |
| Android compileSdk / targetSdk / minSdk | | |

## 결정 로그

| 날짜 | 결정 | 근거 | 상태 |
|---|---|---|---|
| 2026-12-16 | 프로젝트 구조 androidApp / shared / iosApp (AGP 9 대응) | PLAN C2 | 확정 (명세와 일치) |
| 2026-12-16 | 개발은 Claude Code 프로젝트(코디네이터 + 스레드)로 진행, iOS·빌드 확인은 맥 스레드 | PLAN 9장 | 제안 |
| 2026-12-16 | Room 3 채택 | PLAN C1 | 제안 (D2) |
| 2026-12-16 | DataStore 제외, 설정은 Room 테이블 | PLAN C4 | 제안 (D3) |
| 2026-12-16 | Phase 순서: 반복 거래 → 카드 → 카탈로그 | PLAN C5 | 제안 (D4) |
| 2026-12-16 | 저축 = 저축성 계좌 이체 입금 합계, 환불 = 환불일 기준 차감 | PLAN C14 | 제안 (D5) |

## 열린 이슈·블로커

- iOS Compose 한글 입력 품질 미확인 → Phase 1.9 (a)
- 카드 데이터: 대상 카드 목록과 공식 상품설명서 확보 필요 → 병렬 트랙 T1
- Google Play 개발자 계정 생성일 확인 필요(2023-11-13 이후 개인 계정이면 12명 × 14일 비공개 테스트) → T2

## 세션 로그

### 2026-12-16
- 명세 분석, 기술 스택 최신 상태 확인(Room 3, AGP 9, CMP 1.12, Navigation 3), 스토어 정책 확인(Google Play target API 36·비공개 테스트, App Store Xcode 26·개인정보 매니페스트)
- `PLAN.md`, `CLAUDE.md`, `PROGRESS.md` 작성
- 다음: 결정 사항 답변 → Phase 1 착수
