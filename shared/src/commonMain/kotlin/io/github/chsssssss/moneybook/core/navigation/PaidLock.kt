package io.github.chsssssss.moneybook.core.navigation

import androidx.compose.runtime.compositionLocalOf

/** 유료 기능이 잠겨 있는지. 내비게이션 항목에서 읽어 화면에 넘긴다. */
val LocalPaidLocked = compositionLocalOf { false }
