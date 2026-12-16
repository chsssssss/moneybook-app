package io.github.chsssssss.moneybook.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val MoneybookTypography = Typography()

/** 금액 표시용 스타일. 고정폭 숫자(tnum)로 자릿수가 바뀌어도 정렬이 흔들리지 않게 한다. */
object AmountTextStyles {
    val large = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    val medium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val small = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
}
