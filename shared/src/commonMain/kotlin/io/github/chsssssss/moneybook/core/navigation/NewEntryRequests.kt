package io.github.chsssssss.moneybook.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 앱 밖에서 온 '화면 열기' 요청. 화면이 준비되기 전에 와도 [consume]할 때까지 남아 있다. */
abstract class ScreenRequests {
    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    fun request() {
        _pending.value = true
    }

    fun consume() {
        _pending.value = false
    }
}

/** 기록 알림과 위젯에서 온 '새 거래 입력 열기' 요청. */
class NewEntryRequests : ScreenRequests()

/** 잠긴 위젯에서 온 '결제 안내 열기' 요청. */
class UnlockRequests : ScreenRequests()
