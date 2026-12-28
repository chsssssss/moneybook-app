package io.github.chsssssss.moneybook.core.navigation

import androidx.compose.runtime.compositionLocalOf

/** 찾을 수 있는 실제 카드 상품이 있는지. 내비게이션 항목에서 읽어 카드 추가의 첫 화면을 정한다. */
val LocalCatalogSearchAvailable = compositionLocalOf { false }
