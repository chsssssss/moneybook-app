package io.github.chsssssss.moneybook.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 금액 의미 색상. 수입 파랑, 지출 빨강, 저축 초록.
 * 예정 금액은 같은 계열의 연한 색 + "예정" 라벨로 구분한다(색만으로 구분하지 않는다).
 */
@Immutable
data class MoneyColors(
    val income: Color,
    val expense: Color,
    val saving: Color,
    val incomeScheduled: Color,
    val expenseScheduled: Color,
    val savingScheduled: Color,
    val neutral: Color,
    val neutralScheduled: Color,
)

internal val LightMoneyColors = MoneyColors(
    income = Color(0xFF1E5BD8),
    expense = Color(0xFFD63B3B),
    saving = Color(0xFF178A52),
    incomeScheduled = Color(0xFF7FA3EA),
    expenseScheduled = Color(0xFFE99494),
    savingScheduled = Color(0xFF7CC4A0),
    neutral = Color(0xFF1B1B1F),
    neutralScheduled = Color(0xFF8E8E93),
)

internal val DarkMoneyColors = MoneyColors(
    income = Color(0xFF8AB4FF),
    expense = Color(0xFFFF8A80),
    saving = Color(0xFF6FD6A0),
    incomeScheduled = Color(0xFF52688F),
    expenseScheduled = Color(0xFF8F5552),
    savingScheduled = Color(0xFF477A60),
    neutral = Color(0xFFE4E2E6),
    neutralScheduled = Color(0xFF8E8E93),
)

val LocalMoneyColors = staticCompositionLocalOf { LightMoneyColors }
