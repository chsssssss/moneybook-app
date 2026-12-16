package io.github.chsssssss.moneybook.feature.settings.domain.repository

import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeThemeMode(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** 월 시작일(1~28). 저장된 값이 없거나 범위 밖이면 1. */
    fun observeMonthStartDay(): Flow<Int>

    suspend fun setMonthStartDay(day: Int)
}
