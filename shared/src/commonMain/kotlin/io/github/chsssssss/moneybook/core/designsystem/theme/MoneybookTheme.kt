package io.github.chsssssss.moneybook.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 밝은 테마. 흰 바탕 + 포인트 블루 하나. 구역 구분은 연회색 면(surfaceContainer)으로 한다.
 * 글자색은 모두 바탕 대비 4.5:1 이상.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF1F63E6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDF2FD),
    onPrimaryContainer = Color(0xFF0B3A8F),
    secondary = Color(0xFF6B7079),
    onSecondary = Color.White,
    // 칩·탭 선택 표시에 쓰인다(FilterChip 등). 회색 면과 구분되도록 연한 포인트 색.
    secondaryContainer = Color(0xFFE3ECFD),
    onSecondaryContainer = Color(0xFF0B3A8F),
    tertiary = Color(0xFF22A39A),
    onTertiary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF191B1F),
    surface = Color.White,
    onSurface = Color(0xFF191B1F),
    surfaceVariant = Color(0xFFF2F4F7),
    onSurfaceVariant = Color(0xFF6B7079),
    surfaceTint = Color.White,
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF2F4F7),
    surfaceContainerHigh = Color(0xFFECEEF2),
    surfaceContainerHighest = Color(0xFFE5E8EC),
    outline = Color(0xFFD5D9DF),
    outlineVariant = Color(0xFFEDEFF2),
    error = Color(0xFFD12F3A),
    onError = Color.White,
    errorContainer = Color(0xFFFCECED),
    onErrorContainer = Color(0xFF8A1820),
    scrim = Color.Black,
)

/** 어두운 테마. 같은 구조에서 밝기만 반전한다. */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF6EA0FF),
    onPrimary = Color(0xFF0A1F45),
    primaryContainer = Color(0xFF1A2540),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFF9A9CA3),
    onSecondary = Color(0xFF111214),
    secondaryContainer = Color(0xFF24365C),
    onSecondaryContainer = Color(0xFFD6E3FF),
    tertiary = Color(0xFF4CC9BF),
    onTertiary = Color(0xFF00201E),
    background = Color(0xFF111214),
    onBackground = Color(0xFFF2F3F5),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFF2F3F5),
    surfaceVariant = Color(0xFF24262B),
    onSurfaceVariant = Color(0xFF9A9CA3),
    surfaceTint = Color(0xFF111214),
    // 회색 면 위에 올라오는 선택 탭·바텀시트 바탕. 어두운 테마에서는 바탕보다 밝게 해 떠 보이게 한다.
    surfaceBright = Color(0xFF282A30),
    surfaceContainerLowest = Color(0xFF0C0D0F),
    surfaceContainerLow = Color(0xFF17181B),
    surfaceContainer = Color(0xFF1C1D21),
    surfaceContainerHigh = Color(0xFF24262B),
    surfaceContainerHighest = Color(0xFF2C2E34),
    outline = Color(0xFF44474E),
    outlineVariant = Color(0xFF2A2C32),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3B0A0A),
    errorContainer = Color(0xFF4A1A1C),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color.Black,
)

/** 모서리: 칩·입력 10, 칸·버튼 14, 카드 20, 바텀시트 24. */
private val MoneybookShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun MoneybookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val fontFamily = pretendardFontFamily()
    val typography = remember(fontFamily) { moneybookTypography(fontFamily) }
    CompositionLocalProvider(
        LocalMoneyColors provides if (darkTheme) DarkMoneyColors else LightMoneyColors,
        LocalSpacing provides Spacing(),
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = typography,
            shapes = MoneybookShapes,
            content = content,
        )
    }
}

/** `MaterialTheme`처럼 앱 전용 토큰에 접근한다. 예) `MoneybookTheme.moneyColors.expense` */
object MoneybookTheme {
    val moneyColors: MoneyColors
        @Composable @ReadOnlyComposable get() = LocalMoneyColors.current

    val spacing: Spacing
        @Composable @ReadOnlyComposable get() = LocalSpacing.current
}
