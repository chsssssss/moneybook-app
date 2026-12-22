package io.github.chsssssss.moneybook.feature.settings.domain.repository

import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalTime

interface SettingsRepository {
    fun observeThemeMode(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** 월 시작일(1~28). 저장된 값이 없거나 범위 밖이면 1. */
    fun observeMonthStartDay(): Flow<Int>

    suspend fun setMonthStartDay(day: Int)

    /** 저녁 기록 알림. 저장된 값이 없거나 읽을 수 없으면 [EntryReminder]의 기본값. */
    fun observeEntryReminder(): Flow<EntryReminder>

    suspend fun setEntryReminderEnabled(enabled: Boolean)

    suspend fun setEntryReminderTime(time: LocalTime)
}
