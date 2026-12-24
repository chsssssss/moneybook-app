package io.github.chsssssss.moneybook.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.chsssssss.moneybook.MainActivity
import io.github.chsssssss.moneybook.R
import io.github.chsssssss.moneybook.core.util.fitAmount
import io.github.chsssssss.moneybook.feature.ledger.domain.usecase.SpendingSummary
import kotlinx.coroutines.flow.first
import org.koin.mp.KoinPlatform

/**
 * 이번 달 지출과 빠른 기록 버튼(ADR-0020). 놓인 크기에 따라 배치를 고른다.
 *
 * - 낮으면(4×1 등) 한 줄: 지출 + 버튼. 아주 좁으면 버튼을 뺀다.
 * - 넓고 높으면(4×2) 오늘 지출과 이번 달 수입을 더한다.
 * - 그 밖(2×2)은 지출 아래에 버튼.
 *
 * 유료 기능이라 잠겨 있으면 금액 대신 안내를 보이고, 누르면 결제 안내를 연다(ADR-0022).
 *
 * 색은 앱의 화면 테마 설정이 아니라 시스템 라이트·다크를 따른다.
 */
class HomeWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val contents = KoinPlatform.getKoin().get<HomeWidgetUpdater>().content
        // 빈 화면이 먼저 보이지 않게 첫 값을 읽은 뒤 그린다.
        val initial = contents.first()
        provideContent {
            val summary by contents.collectAsState(initial)
            Content(summary)
        }
    }
}

@Composable
private fun Content(summary: SpendingSummary?) {
    val size = LocalSize.current
    val padding = when {
        size.height < TALL_MIN_HEIGHT -> SHORT_PADDING
        size.height < WIDE_MIN_HEIGHT -> COMPACT_PADDING
        else -> PADDING
    }
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(R.drawable.widget_background))
            .clickable(actionStartActivity(mainIntent(LocalContext.current, if (summary == null) MainActivity.ACTION_UNLOCK else Intent.ACTION_MAIN)))
            .padding(horizontal = PADDING, vertical = padding),
        contentAlignment = Alignment.CenterStart,
    ) {
        val width = size.width - PADDING * 2
        when {
            summary == null -> LockedContent(isTall = size.height >= TALL_MIN_HEIGHT, isWide = size.width >= WIDE_MIN_WIDTH)
            size.width >= WIDE_MIN_WIDTH && size.height >= WIDE_MIN_HEIGHT -> WideContent(summary, width)
            size.height >= TALL_MIN_HEIGHT -> SquareContent(summary, width)
            else -> ShortContent(summary, width, showButton = size.width >= SHORT_BUTTON_MIN_WIDTH)
        }
    }
}

/** 잠긴 위젯. 낮으면 앱 이름과 안내만, 낮고 좁으면 안내만 보인다. */
@Composable
private fun LockedContent(isTall: Boolean, isWide: Boolean) {
    val context = LocalContext.current
    // 문구는 좁은 위젯에서 낱말 가운데가 끊기지 않게 두 줄로 나눠 두었고, 넓으면 한 줄로 잇는다.
    val message = context.getString(R.string.widget_locked).let { if (isWide) it.replace('\n', ' ') else it }
    Column(if (isTall) GlanceModifier.fillMaxSize() else GlanceModifier.fillMaxWidth()) {
        if (isTall || isWide) {
            Text(context.getString(R.string.app_name), style = TextStyle(color = LabelColor, fontSize = scaledSp(12f)), maxLines = 1)
        }
        Text(
            message,
            style = TextStyle(color = TitleColor, fontSize = scaledSp(if (isTall) 16f else 14f), fontWeight = FontWeight.Bold),
            maxLines = if (isTall) 3 else 2,
        )
        if (isTall) {
            Spacer(GlanceModifier.defaultWeight())
            Text(
                context.getString(R.string.widget_locked_action),
                style = TextStyle(color = IncomeColor, fontSize = scaledSp(13f), fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SquareContent(summary: SpendingSummary, width: Dp) {
    Column(GlanceModifier.fillMaxSize()) {
        MonthExpense(summary, width, maxSp = 24f)
        Spacer(GlanceModifier.defaultWeight())
        AddButton(R.string.widget_add, GlanceModifier.fillMaxWidth().height(44.dp))
    }
}

@Composable
private fun ShortContent(summary: SpendingSummary, width: Dp, showButton: Boolean) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val amountWidth = if (showButton) width - SHORT_BUTTON_WIDTH - GAP else width
        Box(GlanceModifier.defaultWeight()) { MonthExpense(summary, amountWidth, maxSp = 20f) }
        if (showButton) AddButton(R.string.widget_add_short, GlanceModifier.width(SHORT_BUTTON_WIDTH).height(44.dp), textSp = 24f)
    }
}

@Composable
private fun WideContent(summary: SpendingSummary, width: Dp) {
    val context = LocalContext.current
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.defaultWeight()) { MonthExpense(summary, width - WIDE_BUTTON_WIDTH - GAP, maxSp = 26f) }
            AddButton(R.string.widget_add, GlanceModifier.width(WIDE_BUTTON_WIDTH).height(48.dp))
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            val half = (width - GAP) / 2
            Box(GlanceModifier.defaultWeight()) {
                LabeledAmount(context.getString(R.string.widget_today_expense), summary.todayExpense, ExpenseColor, half, maxSp = 16f)
            }
            Spacer(GlanceModifier.width(GAP))
            Box(GlanceModifier.defaultWeight()) {
                LabeledAmount(context.getString(R.string.widget_month_income, summary.month), summary.monthIncome, IncomeColor, half, maxSp = 16f)
            }
        }
    }
}

@Composable
private fun MonthExpense(summary: SpendingSummary, width: Dp, maxSp: Float) = LabeledAmount(
    label = LocalContext.current.getString(R.string.widget_month_expense, summary.month),
    amount = summary.monthExpense,
    color = ExpenseColor,
    width = width,
    maxSp = maxSp,
)

@Composable
private fun LabeledAmount(label: String, amount: Long, color: ColorProvider, width: Dp, maxSp: Float) {
    val fontScale = LocalContext.current.resources.configuration.fontScale
    val fitted = fitAmount(amount, width.value, cappedSp(maxSp, fontScale), MIN_AMOUNT_SP / fontScale, fontScale)
    Column {
        Text(label, style = TextStyle(color = LabelColor, fontSize = scaledSp(12f)), maxLines = 1)
        Text(fitted.text, style = TextStyle(color = color, fontSize = fitted.sizeSp.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
private fun AddButton(textId: Int, modifier: GlanceModifier, textSp: Float = 15f) {
    val context = LocalContext.current
    val description = context.getString(R.string.widget_add_description)
    Box(
        modifier = modifier
            .background(ImageProvider(R.drawable.widget_button_background))
            .clickable(actionStartActivity(mainIntent(context, MainActivity.ACTION_NEW_ENTRY)))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            context.getString(textId),
            style = TextStyle(color = OnButtonColor, fontSize = scaledSp(textSp), fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/** 이미 열린 앱이 있으면 새로 만들지 않고 그 화면을 앞으로 가져온다(기록 알림과 같은 방식). */
private fun mainIntent(context: Context, action: String): Intent =
    Intent(context, MainActivity::class.java)
        .setAction(action)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

@Composable
private fun scaledSp(size: Float): TextUnit = cappedSp(size, LocalContext.current.resources.configuration.fontScale).sp

/** 위젯은 칸 크기가 정해져 있어 시스템 글씨 배율을 [MAX_FONT_SCALE]까지만 따른다. */
private fun cappedSp(size: Float, fontScale: Float): Float = size * minOf(fontScale, MAX_FONT_SCALE) / fontScale

private const val MAX_FONT_SCALE = 1.3f
private const val MIN_AMOUNT_SP = 13f

private val PADDING = 14.dp
private val COMPACT_PADDING = 8.dp
private val SHORT_PADDING = 4.dp
private val GAP = 10.dp
private val TALL_MIN_HEIGHT = 116.dp
private val WIDE_MIN_WIDTH = 245.dp
private val WIDE_MIN_HEIGHT = 136.dp
private val WIDE_BUTTON_WIDTH = 108.dp
private val SHORT_BUTTON_WIDTH = 48.dp
private val SHORT_BUTTON_MIN_WIDTH = 170.dp

// 앱 테마(MoneyColors·MoneybookTheme)와 같은 값. 배경색은 res/values(-night)/colors.xml에 있다.
private val ExpenseColor = ColorProvider(day = Color(0xFFD12F3A), night = Color(0xFFFF8A80))
private val IncomeColor = ColorProvider(day = Color(0xFF1F63E6), night = Color(0xFF6EA0FF))
private val LabelColor = ColorProvider(day = Color(0xFF6B7079), night = Color(0xFF9A9CA3))
private val TitleColor = ColorProvider(day = Color(0xFF15171A), night = Color(0xFFF2F3F5))
private val OnButtonColor = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF0A1F45))
