package io.github.chsssssss.moneybook.core.datetime

import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/**
 * 화면들이 함께 보는 오늘 날짜. 앱을 켜 둔 채 날이 바뀔 수 있으므로, 앱이 보일 때마다 [refresh]로 새로 읽는다.
 * 앱 전체에서 하나만 만든다. 한 번만 쓰는 날짜(입력 기본값 등)는 `GetTodayUseCase`로 그때 읽는다.
 */
class CurrentDate(private val clock: Clock, private val timeZone: () -> TimeZone) {
    private val _today = MutableStateFlow(read())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    fun refresh() {
        _today.value = read()
    }

    private fun read(): LocalDate = clock.todayIn(timeZone())
}
