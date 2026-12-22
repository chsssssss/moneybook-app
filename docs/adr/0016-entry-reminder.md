# ADR-0016 저녁 기록 알림

- 상태: 확정 (2026-12-22, 사용자 승인: `app_settings` 항목 추가, 플랫폼 기본 API, 새 라이브러리 없음)
- 관련: ADR-0006(설정 저장), `EntryReminderPlanner.kt`, `EntryReminderUseCases.kt`

## 배경

저녁에 "오늘 쓴 돈 기록하셨나요?"를 물어보는 알림이 필요하다. 서버가 없으므로 기기 안에서 예약하는 로컬 알림으로 만든다.

## 결정

- 설정은 `app_settings`의 키 `entry_reminder_enabled`(기본 false), `entry_reminder_time`(기본 21:00). DB 버전은 그대로 8.
- 그날 날짜로 된 확정 거래가 하나라도 있으면 알리지 않는다. 자동 확정된 정기 거래와 '수입·지출에서 제외' 거래도 기록으로 본다.
- 날짜 계산은 공통 순수 함수 `EntryReminderPlanner`가 맡고, 플랫폼은 받은 시각을 예약만 한다. 설정·거래가 바뀔 때와 앱이 앞으로 올 때 다시 예약한다.
- Android: `AlarmManager.setAndAllowWhileIdle`로 다음 하나만 예약하고, 울리면 그날 기록을 다시 확인한 뒤 띄우고 다음 것을 예약한다. 재부팅·앱 업데이트·시각 변경 때도 다시 예약한다.
- iOS: 알림 시각에 앱 코드를 실행할 수 없어 30일치를 날마다 하나씩 예약한다. 거래를 입력하면 그날 예약을 뺀다.
- 알림 권한은 사용자가 켤 때만 묻는다. 거부하면 켜지 않고 안내한다.
- 알림을 누르면 보던 화면 위에 새 거래 입력을 연다.

## 대안

- 정확한 알람(`SCHEDULE_EXACT_ALARM`): 별도 권한이 필요하고 이 용도에는 몇 분 늦어도 된다.
- WorkManager: 새 라이브러리가 필요하다.
- iOS 반복 알림 하나: 이미 기록한 날만 빼는 것이 안 된다.

## 영향

- Android 알림은 시스템 사정에 따라 조금 늦을 수 있다. 날짜가 넘어가면 띄우지 않는다.
- iOS에서 앱을 30일 넘게 열지 않으면 알림이 멈춘다. 다시 열면 이어진다.
- Android 권한 추가: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`.
