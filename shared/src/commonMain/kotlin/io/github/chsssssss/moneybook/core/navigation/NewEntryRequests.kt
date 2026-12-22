package io.github.chsssssss.moneybook.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 앱 밖(기록 알림)에서 온 '새 거래 입력 열기' 요청. 화면이 준비되기 전에 와도 [consume]할 때까지 남아 있다.
 */
class NewEntryRequests {
    private val _pending = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    fun request() {
        _pending.value = true
    }

    fun consume() {
        _pending.value = false
    }
}
