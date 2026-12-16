package io.github.chsssssss.moneybook.feature.settings.data.repository

import io.github.chsssssss.moneybook.feature.settings.data.local.AppSettingsDao
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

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

    private fun parseThemeMode(value: String): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == value } ?: ThemeMode.SYSTEM
}

/** `app_settings.key` 값. 이름을 바꾸면 기존 사용자 설정을 못 읽으므로 바꾸지 않는다. */
internal object SettingKeys {
    const val THEME_MODE = "theme_mode"
}
