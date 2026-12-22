package io.github.chsssssss.moneybook.feature.settings.domain.model

import kotlinx.datetime.LocalTime

/** 저녁 기록 알림 설정. 권한을 물어야 하므로 기본은 꺼짐이고, 시간 기본값은 밤 9시. */
data class EntryReminder(
    val enabled: Boolean = false,
    val time: LocalTime = DEFAULT_TIME,
) {
    companion object {
        val DEFAULT_TIME: LocalTime = LocalTime(21, 0)

        /** 설정에서 고를 수 있는 시간: 18:00~23:30, 30분 간격. */
        val TIME_OPTIONS: List<LocalTime> = (18..23).flatMap { hour -> listOf(LocalTime(hour, 0), LocalTime(hour, 30)) }
    }
}

/** 알림에 보이는 문구. [channelName]은 Android 알림 채널 이름. */
data class EntryReminderText(
    val title: String,
    val body: String,
    val channelName: String,
)
