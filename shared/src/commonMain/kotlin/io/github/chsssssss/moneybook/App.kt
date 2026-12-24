package io.github.chsssssss.moneybook

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.feature.settings.domain.model.ThemeMode
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun App(viewModel: AppViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val newEntryRequested by viewModel.newEntryRequested.collectAsStateWithLifecycle()
    val unlockRequested by viewModel.unlockRequested.collectAsStateWithLifecycle()
    // 앱 시작과 포그라운드 복귀마다 빠진 정기 거래 일정을 채운다.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onForeground() }
    val darkTheme = when (state.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MoneybookTheme(darkTheme = darkTheme) {
        MoneybookNavigation(
            newEntryRequested = newEntryRequested,
            onNewEntryOpened = viewModel::onNewEntryOpened,
            unlockRequested = unlockRequested,
            onUnlockOpened = viewModel::onUnlockOpened,
            isPaidLocked = state.isPaidLocked,
        )
    }
}
