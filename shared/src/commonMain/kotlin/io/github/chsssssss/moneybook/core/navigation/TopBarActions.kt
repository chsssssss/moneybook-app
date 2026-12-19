package io.github.chsssssss.moneybook.core.navigation

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 공통 탑바 오른쪽에 화면별 버튼(예: 거래 삭제)을 올리는 자리.
 *
 * 탑바는 [AppNavigation]의 Scaffold 하나뿐이라 화면이 직접 그릴 수 없다. 화면은 [TopBarActions]로
 * 버튼을 등록하고, 탑바는 등록한 화면([owner])이 지금 맨 위 화면일 때만 그린다(전환 중 깜빡임 방지).
 */
@Stable
class TopBarActionsState {
    var owner: Any? by mutableStateOf(null)
        private set
    var content: (@Composable RowScope.() -> Unit)? by mutableStateOf(null)
        private set

    internal fun set(owner: Any, content: @Composable RowScope.() -> Unit) {
        this.owner = owner
        this.content = content
    }

    internal fun clear(owner: Any) {
        if (this.owner == owner) {
            this.owner = null
            content = null
        }
    }
}

val LocalTopBarActions = staticCompositionLocalOf { TopBarActionsState() }

/** [owner](보통 화면의 내비게이션 키)가 맨 위 화면일 때 탑바 오른쪽에 [content]를 보인다. */
@Composable
fun TopBarActions(owner: Any, content: @Composable RowScope.() -> Unit) {
    val state = LocalTopBarActions.current
    val latest by rememberUpdatedState(content)
    DisposableEffect(state, owner) {
        state.set(owner) { latest() }
        onDispose { state.clear(owner) }
    }
}
