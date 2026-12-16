package io.github.chsssssss.moneybook.feature.settings.domain.repository

import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeThemeMode(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)
}
