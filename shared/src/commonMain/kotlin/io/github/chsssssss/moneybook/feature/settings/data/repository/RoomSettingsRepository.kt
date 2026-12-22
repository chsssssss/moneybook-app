package io.github.chsssssss.moneybook.feature.settings.data.repository

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.settings.data.local.AppSettingsDao
import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminder
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalTime

class RoomSettingsRepository(
    private val dao: AppSettingsDao,
    private val clock: Clock,
) : SettingsRepository {

    override fun observeThemeMode(): Flow<ThemeMode> =
        dao.observeValue(SettingKeys.THEME_MODE)
            .map { stored -> stored?.let(::parseThemeMode) ?: ThemeMode.SYSTEM }
            .distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        dao.put(SettingKeys.THEME_MODE, mode.name, clock.now())
    }

    override fun observeMonthStartDay(): Flow<Int> =
        dao.observeValue(SettingKeys.MONTH_START_DAY)
            .map { stored ->
                stored?.toIntOrNull()?.takeIf { it in LedgerPeriod.MIN_START_DAY..LedgerPeriod.MAX_START_DAY }
                    ?: LedgerPeriod.DEFAULT_START_DAY
            }
            .distinctUntilChanged()

    override suspend fun setMonthStartDay(day: Int) {
        require(day in LedgerPeriod.MIN_START_DAY..LedgerPeriod.MAX_START_DAY) { "월 시작일 범위 밖: $day" }
        dao.put(SettingKeys.MONTH_START_DAY, day.toString(), clock.now())
    }

    override fun observeEntryReminder(): Flow<EntryReminder> =
        combine(
            dao.observeValue(SettingKeys.ENTRY_REMINDER_ENABLED),
            dao.observeValue(SettingKeys.ENTRY_REMINDER_TIME),
        ) { enabled, time ->
            EntryReminder(
                enabled = enabled?.toBooleanStrictOrNull() ?: false,
                time = time?.let(::parseTime) ?: EntryReminder.DEFAULT_TIME,
            )
        }.distinctUntilChanged()

    override suspend fun setEntryReminderEnabled(enabled: Boolean) {
        dao.put(SettingKeys.ENTRY_REMINDER_ENABLED, enabled.toString(), clock.now())
    }

    override suspend fun setEntryReminderTime(time: LocalTime) {
        dao.put(SettingKeys.ENTRY_REMINDER_TIME, time.toString(), clock.now())
    }

    private fun parseTime(value: String): LocalTime? =
        try {
            LocalTime.parse(value)
        } catch (e: IllegalArgumentException) {
            null
        }

    private fun parseThemeMode(value: String): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == value } ?: ThemeMode.SYSTEM
}

/** `app_settings.key` 값. 이름을 바꾸면 기존 사용자 설정을 못 읽으므로 바꾸지 않는다. */
internal object SettingKeys {
    const val THEME_MODE = "theme_mode"
    const val MONTH_START_DAY = "month_start_day"

    /** "true"·"false". */
    const val ENTRY_REMINDER_ENABLED = "entry_reminder_enabled"

    /** ISO-8601 시각(예: 21:00). */
    const val ENTRY_REMINDER_TIME = "entry_reminder_time"
}
