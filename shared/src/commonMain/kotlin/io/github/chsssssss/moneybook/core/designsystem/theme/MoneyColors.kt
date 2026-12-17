package io.github.chsssssss.moneybook.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 금액 의미 색상. 수입은 포인트 블루, 지출은 빨강, 이체·저축은 기본 글자색으로 차분하게 둔다.
 * 금액에는 +, − 부호도 붙여 색만으로 구분하지 않는다.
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
    /** 카테고리·결제수단 비중 차트 색. 서로 밝기도 달라 구분되게 고른다. 순서대로 돌려 쓴다. */
    val chart: List<Color>,
)

internal val LightMoneyColors = MoneyColors(
    income = Color(0xFF1F63E6),
    expense = Color(0xFFD12F3A),
    saving = Color(0xFF191B1F),
    incomeScheduled = Color(0xFF7FA3EA),
    expenseScheduled = Color(0xFFE99494),
    savingScheduled = Color(0xFF8E9299),
    neutral = Color(0xFF191B1F),
    neutralScheduled = Color(0xFF8E9299),
    chart = listOf(
        Color(0xFF1F63E6), Color(0xFFF08C3A), Color(0xFF22A39A), Color(0xFFA065D8),
        Color(0xFFE5B43A), Color(0xFF7FA3EA), Color(0xFFD9708A), Color(0xFF8E9299),
    ),
)

internal val DarkMoneyColors = MoneyColors(
    income = Color(0xFF6EA0FF),
    expense = Color(0xFFFF8A80),
    saving = Color(0xFFF2F3F5),
    incomeScheduled = Color(0xFF4A6496),
    expenseScheduled = Color(0xFF8F5552),
    savingScheduled = Color(0xFF6B6E75),
    neutral = Color(0xFFF2F3F5),
    neutralScheduled = Color(0xFF6B6E75),
    chart = listOf(
        Color(0xFF6EA0FF), Color(0xFFF5A35C), Color(0xFF4CC9BF), Color(0xFFBC8CEB),
        Color(0xFFF0CC66), Color(0xFF3F6FC4), Color(0xFFE891A6), Color(0xFF9A9CA3),
    ),
)

val LocalMoneyColors = staticCompositionLocalOf { LightMoneyColors }
