# ADR-0020 Android 홈 화면 위젯

- 상태: 확정 (2026-12-23, 사용자 승인: 계획·시안, Glance 추가)
- 관련: PLAN C11, ADR-0016(새 거래 입력 열기), `SpendingSummaryUseCases.kt`, `androidApp/.../widget/`

## 배경

앱을 열지 않고 이번 달 지출을 보고 바로 기록할 수 있는 위젯이 필요하다. iOS 위젯은 WidgetKit으로 따로 만든다(이번 범위 아님).

## 결정

- `androidx.glance:glance-appwidget` 1.2.0(안정판)을 `androidApp`에만 넣는다.
- 위젯은 하나이고 놓인 크기로 배치를 고른다. 2×2(기본)와 4×1은 이번 달 지출과 기록 버튼, 4×2는 오늘 지출과 이번 달 수입을 더한다. 아주 좁으면 버튼을 뺀다.
- 합계는 공통 `ObserveSpendingSummaryUseCase`가 `LedgerTotals` 규칙으로 원본 거래에서 계산한다. 값을 따로 저장하지 않는다. 월 시작일 설정을 따른다.
- 위젯은 앱과 같은 프로세스에서 같은 DB 인스턴스를 읽는다. PLAN C11의 스냅샷 방식은 프로세스가 다른 iOS에만 필요하다.
- 갱신: 앱 프로세스가 살아 있는 동안 합계가 바뀔 때마다, 그리고 날짜가 바뀔 때. 날짜는 `AlarmManager.setWindow`(기기를 깨우지 않음, 10분 범위)로 다음 자정 하나만 예약하고, 시각·시간대 변경 때도 다시 그린다. 주기 갱신(`updatePeriodMillis`)은 쓰지 않는다.
- 금액 누름 → 앱, 기록 버튼 → 새 거래 입력(`MainActivity.ACTION_NEW_ENTRY`, 기록 알림과 같음).
- 위젯은 글자 크기를 자동으로 줄일 수 없어 `fitAmount`가 너비에 맞는 크기를 고른다. 너무 작아지면 만 단위로 쓴다. 시스템 글씨 배율은 1.3까지만 따른다.
- 위젯 이름·설명·문구는 시스템이 직접 읽어야 하므로 Compose 리소스가 아니라 `androidApp`의 Android 문자열 리소스에 둔다.

## 대안

- 기본 RemoteViews(XML): 새 라이브러리와 권한이 없지만 크기별 레이아웃과 갱신 코드를 직접 써야 한다.

## 영향

- WorkManager 2.7.1, DataStore 1.0.0, Room 2.2.5가 함께 들어온다. DataStore는 Glance 내부에서만 쓰며 앱 설정은 계속 `app_settings`에 둔다(D3 유지).
- 권한 자동 추가: `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`(실행 중에 묻지 않는 권한).
- 라이트·다크는 앱 테마 설정이 아니라 시스템을 따르고, 글꼴은 시스템 글꼴이다(Pretendard 사용 불가).
- 고정 지출 자동 확정은 지금처럼 앱을 열 때 처리되므로, 그 전까지 위젯 합계에 들어가지 않는다.
- 유료 기능 후보지만 결제 잠금은 넣지 않았다.
