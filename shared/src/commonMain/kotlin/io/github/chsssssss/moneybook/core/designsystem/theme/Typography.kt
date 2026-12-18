package io.github.chsssssss.moneybook.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.pretendard_bold
import moneybook.shared.generated.resources.pretendard_medium
import moneybook.shared.generated.resources.pretendard_regular
import moneybook.shared.generated.resources.pretendard_semibold
import org.jetbrains.compose.resources.Font

/**
 * 앱 전체 글꼴. Pretendard(SIL OFL 1.1, `files/licenses/pretendard_ofl.txt`) 4개 굵기를 번들한다.
 * 쓰지 않는 굵기(Light, ExtraBold 등)를 요청하면 가장 가까운 굵기로 대체된다.
 */
@Composable
internal fun pretendardFontFamily(): FontFamily = FontFamily(
    Font(Res.font.pretendard_regular, FontWeight.Normal),
    Font(Res.font.pretendard_medium, FontWeight.Medium),
    Font(Res.font.pretendard_semibold, FontWeight.SemiBold),
    Font(Res.font.pretendard_bold, FontWeight.Bold),
)

/**
 * Material3 글자 단계를 Pretendard로 바꾼다. 크기·줄 높이는 Material 기본값을 따르고,
 * 한글이 넓어 보이지 않도록 자간을 0 이하로, 제목 계열은 굵게 조정한다.
 */
internal fun moneybookTypography(fontFamily: FontFamily): Typography {
    val base = Typography()
    fun TextStyle.with(weight: FontWeight, letterSpacing: TextUnit = 0.sp) =
        copy(fontFamily = fontFamily, fontWeight = weight, letterSpacing = letterSpacing)
    return Typography(
        displayLarge = base.displayLarge.with(FontWeight.Bold, (-1).sp),
        displayMedium = base.displayMedium.with(FontWeight.Bold, (-0.8).sp),
        displaySmall = base.displaySmall.with(FontWeight.Bold, (-0.6).sp),
        headlineLarge = base.headlineLarge.with(FontWeight.Bold, (-0.6).sp),
        headlineMedium = base.headlineMedium.with(FontWeight.Bold, (-0.5).sp),
        headlineSmall = base.headlineSmall.with(FontWeight.Bold, (-0.4).sp),
        titleLarge = base.titleLarge.with(FontWeight.Bold, (-0.3).sp),
        titleMedium = base.titleMedium.with(FontWeight.SemiBold, (-0.2).sp),
        titleSmall = base.titleSmall.with(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.with(FontWeight.Normal, (-0.2).sp),
        bodyMedium = base.bodyMedium.with(FontWeight.Normal, (-0.1).sp),
        bodySmall = base.bodySmall.with(FontWeight.Normal),
        labelLarge = base.labelLarge.with(FontWeight.SemiBold),
        labelMedium = base.labelMedium.with(FontWeight.Medium),
        labelSmall = base.labelSmall.with(FontWeight.Medium),
    )
}

/**
 * 금액 표시용 스타일. 고정폭 숫자(tnum)로 자릿수가 바뀌어도 정렬이 흔들리지 않게 한다.
 * 글꼴은 현재 테마의 글꼴(Pretendard)을 따른다.
 */
object AmountTextStyles {
    val large: TextStyle
        @Composable @ReadOnlyComposable
        get() = amountStyle(28.sp, FontWeight.Bold, (-0.6).sp)

    val medium: TextStyle
        @Composable @ReadOnlyComposable
        get() = amountStyle(17.sp, FontWeight.SemiBold, (-0.2).sp)

    val small: TextStyle
        @Composable @ReadOnlyComposable
        get() = amountStyle(13.sp, FontWeight.Medium, 0.sp)

    @Composable @ReadOnlyComposable
    private fun amountStyle(size: TextUnit, weight: FontWeight, letterSpacing: TextUnit) = TextStyle(
        fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
        fontSize = size,
        fontWeight = weight,
        letterSpacing = letterSpacing,
        fontFeatureSettings = "tnum",
    )
}
