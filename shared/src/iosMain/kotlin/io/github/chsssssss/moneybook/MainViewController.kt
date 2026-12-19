package io.github.chsssssss.moneybook

import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController

/**
 * iOS 진입점. 키보드가 올라올 때 화면 전체를 밀어 올리는 기본 동작을 끄고, 각 화면의 `imePadding`만 쓴다
 * (둘 다 쓰면 키보드 위에 빈 영역이 생긴다).
 */
fun MainViewController() = ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) { App() }
