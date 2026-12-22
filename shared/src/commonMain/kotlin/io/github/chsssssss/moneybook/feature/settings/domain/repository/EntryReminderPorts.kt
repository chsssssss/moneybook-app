package io.github.chsssssss.moneybook.feature.settings.domain.repository

import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminderText
import kotlin.time.Instant

/**
 * 기기 안에서 도는 로컬 알림 예약(서버 없음).
 * 구현: Android `AlarmEntryReminderScheduler`(androidApp, AlarmManager), iOS `IosEntryReminderScheduler`(UserNotifications).
 */
interface EntryReminderScheduler {
    /** 이전 예약을 모두 지우고 [triggers](이른 순서)로 바꾼다. 빈 목록이면 지우기만 한다. */
    suspend fun replaceAll(triggers: List<Instant>)
}

/** 시스템 알림 권한. */
interface NotificationPermission {
    suspend fun isGranted(): Boolean

    /** 필요하면 시스템 권한 창을 띄운다. 이미 거부해 창이 뜨지 않으면 바로 false. */
    suspend fun request(): Boolean
}

/** 알림 문구(리소스)를 읽는다. */
interface EntryReminderTextProvider {
    suspend fun text(): EntryReminderText
}
