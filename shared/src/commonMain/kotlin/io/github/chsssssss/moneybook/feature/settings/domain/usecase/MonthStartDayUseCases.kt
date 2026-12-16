package io.github.chsssssss.moneybook.feature.settings.domain.usecase

import io.github.chsssssss.moneybook.core.model.LedgerPeriod
import io.github.chsssssss.moneybook.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class ObserveMonthStartDayUseCase(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<Int> = repository.observeMonthStartDay()
}

/** 월 시작일을 바꾼다. 1~28 밖이면 false(저장하지 않음). */
class SetMonthStartDayUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(day: Int): Boolean {
        if (day !in LedgerPeriod.MIN_START_DAY..LedgerPeriod.MAX_START_DAY) return false
        repository.setMonthStartDay(day)
        return true
    }
}
