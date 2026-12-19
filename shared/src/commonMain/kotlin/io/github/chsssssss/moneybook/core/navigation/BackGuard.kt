package io.github.chsssssss.moneybook.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 뒤로 가기(탑바 화살표·시스템 뒤로·iOS 밀어서 뒤로)를 화면이 가로채는 자리.
 *
 * 뒤로 가기는 [AppNavigation]의 탑바와 NavDisplay `onBack`이 처리하므로, 입력 중인 화면이 "버릴까요?"를
 * 물으려면 여기 등록한다. 등록한 화면([owner])이 맨 위 화면일 때만 [intercept]가 동작한다.
 */
@Stable
class BackGuardState {
    private var owner: Any? by mutableStateOf(null)
    private var onBackAttempt: (() -> Unit)? by mutableStateOf(null)

    internal fun set(owner: Any, onBackAttempt: () -> Unit) {
        this.owner = owner
        this.onBackAttempt = onBackAttempt
    }

    internal fun clear(owner: Any) {
        if (this.owner == owner) {
            this.owner = null
            onBackAttempt = null
        }
    }

    /** [currentKey] 화면이 뒤로 가기를 가로챘으면 true(호출한 쪽은 화면을 닫지 않는다). */
    fun intercept(currentKey: Any): Boolean {
        val handler = onBackAttempt ?: return false
        if (owner != currentKey) return false
        handler()
        return true
    }
}

val LocalBackGuard = staticCompositionLocalOf { BackGuardState() }

/** [enabled]인 동안 [owner] 화면의 뒤로 가기를 막고 [onBackAttempt]를 부른다. */
@Composable
fun BackGuard(owner: Any, enabled: Boolean, onBackAttempt: () -> Unit) {
    val state = LocalBackGuard.current
    val latest by rememberUpdatedState(onBackAttempt)
    DisposableEffect(state, owner, enabled) {
        if (enabled) state.set(owner) { latest() } else state.clear(owner)
        onDispose { state.clear(owner) }
    }
}
