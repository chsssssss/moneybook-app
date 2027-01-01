package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chsssssss.moneybook.core.designsystem.theme.AmountTextStyles
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import kotlinx.coroutines.flow.collectLatest
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_check
import moneybook.shared.generated.resources.ic_chevron_right
import moneybook.shared.generated.resources.ic_expand_more
import moneybook.shared.generated.resources.tx_quick_add_description
import moneybook.shared.generated.resources.tx_quick_add_man
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * [NumberKeypad]로 넣는 큰 금액 칸. 입력 중([active])이면 포인트 색 숫자 + 깜빡이는 커서 + 포인트 색 밑줄로 보여 준다.
 * 0원이면 흐린 "0"을 자리 표시로 둔다.
 *
 * @param question 위에 보이는 질문(예: "얼마인가요?")
 * @param error 금액이 빠졌을 때 등 아래에 빨갛게 보일 글. null이면 정상
 * @param signStyle 부호 표시. 방향이 있는 금액이면 [amount]에 부호를 넣어 준다
 */
@Composable
fun AmountInputField(
    amount: Long,
    question: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    error: String? = null,
    signStyle: MoneyFormatter.SignStyle = MoneyFormatter.SignStyle.NEGATIVE_ONLY,
    /** 다음 숫자가 이 금액을 지우고 새로 쓰면 true. 글을 골라 둔 것처럼 바탕을 칠한다. */
    replacesOnType: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val missing = error != null
    val colors = MaterialTheme.colorScheme
    val spacing = MoneybookTheme.spacing
    Column(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = spacing.sm),
    ) {
        Text(
            question,
            style = MaterialTheme.typography.titleSmall,
            color = if (active) colors.primary else colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(spacing.xs))
        val amountColor = when {
            missing -> colors.error
            active -> colors.primary
            else -> colors.onSurface
        }
        val amountStyle = AmountTextStyles.large.copy(fontSize = AMOUNT_FONT_SIZE)
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 큰 금액은 글자를 줄여 한 줄에 다 보이게 한다(잘림·말줄임 없음). 커서 자리는 남긴다.
            FitText(
                MoneyFormatter.format(amount, signStyle),
                style = amountStyle,
                // 아직 입력 전(0원)이면 흐리게: 자리 표시처럼 보이게 한다.
                color = if (amount == 0L && !missing) colors.onSurfaceVariant.copy(alpha = PLACEHOLDER_ALPHA) else amountColor,
                minFontSize = AMOUNT_MIN_FONT_SIZE,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .background(
                        if (active && replacesOnType && amount != 0L) colors.primaryContainer else Color.Transparent,
                        MaterialTheme.shapes.extraSmall,
                    ),
            )
            if (active) BlinkingCursor(color = colors.primary, height = AMOUNT_CURSOR_HEIGHT)
        }
        Spacer(Modifier.height(spacing.xs))
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (active || missing) 2.dp else 1.dp)
                .background(
                    when {
                        missing -> colors.error
                        active -> colors.primary
                        else -> colors.outlineVariant
                    },
                ),
        )
        // 큰 금액은 만·억 단위로 한 번 더 읽어 준다(예: 1만 2,000원).
        if (amount >= KOREAN_READING_MIN) {
            Text(
                MoneyFormatter.formatKorean(amount),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = spacing.xs),
            )
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error) }
    }
}

/** 입력 중인 칸 끝의 깜빡이는 세로 막대(0.5초 보임, 0.5초 숨김). */
@Composable
private fun BlinkingCursor(color: Color, height: Dp) {
    val transition = rememberInfiniteTransition()
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = CURSOR_BLINK_MILLIS
                1f at 0
                1f at CURSOR_BLINK_MILLIS / 2 - 1
                0f at CURSOR_BLINK_MILLIS / 2
                0f at CURSOR_BLINK_MILLIS
            },
        ),
    )
    Box(
        Modifier
            .padding(start = MoneybookTheme.spacing.xxs)
            .width(2.dp)
            .height(height)
            .alpha(alpha)
            .background(color),
    )
}

/** 키패드 위 빠른 입력 버튼. 지금 금액에 더할 만 원 단위 금액을 넘긴다. */
@Composable
fun QuickAddRow(onAdd: (amount: Long) -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        QUICK_ADD_MAN.forEach { man ->
            val description = stringResource(Res.string.tx_quick_add_description, man)
            FilledTonalButton(
                onClick = { onAdd(man * MAN) },
                modifier = Modifier.weight(1f).semantics { contentDescription = description },
                contentPadding = PaddingValues(horizontal = spacing.xxs),
            ) { Text(stringResource(Res.string.tx_quick_add_man, man), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/**
 * 단계로 나눈 입력 화면의 틀: 스크롤되는 내용과 아래 고정 버튼.
 *
 * @param buttonLabel 다음, 확인, 저장 등
 */
@Composable
fun StepScaffold(
    buttonLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    buttonEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
            content = content,
        )
        StepButton(buttonLabel, onConfirm, enabled = buttonEnabled)
    }
}

/** 단계 화면 아래의 고정 버튼. */
@Composable
fun StepButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val spacing = MoneybookTheme.spacing
    PrimaryActionButton(
        label,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.padding(horizontal = spacing.lg).padding(top = spacing.sm, bottom = spacing.lg),
    )
}

/**
 * 앞 단계에서 적은 유형과 금액을 보여 주는 회색 줄. 누르면 금액 단계로 돌아간다.
 *
 * @param supporting 오른쪽에 작게 보일 글(날짜, 카테고리 등)
 */
@Composable
fun StepAmountBar(
    typeLabel: String,
    typeColor: Color,
    amount: Long,
    supporting: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val supportingText: @Composable () -> Unit = {
        Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    // 글씨를 크게 쓰면 금액이 아주 작아지므로 보조 글을 아래 줄로 내린다.
    val stacked = isAmountBelowText()
    GrayRow(onClick, modifier) {
        Text(typeLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = typeColor)
        Column(Modifier.weight(1f)) {
            FitText(
                MoneyFormatter.format(amount),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (stacked) supportingText()
        }
        if (!stacked) supportingText()
    }
}

/** 이름과 지금 값을 보여 주는 회색 버튼 줄(예: 기타 설정). [highlighted]면 값을 포인트 색으로 한다. */
@Composable
fun ValueRow(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    GrayRow(onClick, modifier) {
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (highlighted) colors.primary else colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 이름과 지금 값을 보여 주고, 누르면 그 자리에서 아래로 펼쳐지는 칸. 펼치면 키보드를 내리고 내용이 보이게 스크롤한다.
 *
 * @param highlighted 값을 포인트색으로 강조할지
 */
@Composable
fun ExpandableCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .revealWhen(expanded)
            .clip(shape)
            .background(if (expanded) Color.Transparent else colors.surfaceContainer)
            .then(if (expanded) Modifier.border(1.dp, colors.primary, shape) else Modifier),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .expandable(expanded) { expanded = !expanded }
                .heightIn(min = GRAY_ROW_HEIGHT)
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (highlighted) colors.primary else colors.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            ExpandIcon(expanded)
        }
        if (expanded) ExpandedContent(Modifier.padding(horizontal = spacing.lg), content)
    }
}

@Composable
private fun ExpandedContent(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(
        modifier.fillMaxWidth().padding(bottom = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        content = content,
    )
}

@Composable
private fun ExpandIcon(expanded: Boolean) {
    Icon(
        painterResource(Res.drawable.ic_expand_more),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.rotate(if (expanded) 180f else 0f),
    )
}

/** 누르면 펼치고 접는 줄. 화면 읽기 기능에 펼쳐졌는지 알려 준다. */
fun Modifier.expandable(expanded: Boolean, onToggle: () -> Unit): Modifier =
    clickable(role = Role.Button, onClick = onToggle).semantics {
        if (expanded) {
            collapse { onToggle(); true }
        } else {
            expand { onToggle(); true }
        }
    }

/** [visible]이 되면 키보드를 내리고 이 칸이 화면에 들어오게 스크롤한다. 내용이 늘어나면 늘어난 곳까지 다시 스크롤한다. */
@Composable
private fun Modifier.revealWhen(visible: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val focusManager = LocalFocusManager.current
    var height by remember { mutableIntStateOf(0) }
    LaunchedEffect(visible) { if (visible) focusManager.clearFocus() }
    LaunchedEffect(visible, height) { if (visible) requester.bringIntoView() }
    // 줄어들 때는 스크롤하지 않도록 가장 컸던 높이만 본다.
    return bringIntoViewRequester(requester).onSizeChanged { height = if (visible) maxOf(height, it.height) else 0 }
}

/**
 * 입력 칸([field])과 그 결과를 보여 주는 바로 아래 줄([result]). 입력하는 동안 키보드가 [result]를 가리지 않게 함께 스크롤한다.
 *
 * @param text 입력 칸의 글. 바뀔 때마다 보이는지 다시 확인한다
 */
@Composable
fun FieldWithResult(text: String, field: @Composable (Modifier) -> Unit, result: @Composable () -> Unit) {
    val spacing = MoneybookTheme.spacing
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime
    var focused by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // 결과 줄이 펼쳐져 있어도 접힌 줄 높이만큼만 본다. 전체를 보이려다 입력 칸이 밀려나면 안 된다.
    val visible = with(density) { Rect(0f, 0f, size.width.toFloat(), size.height + (spacing.lg + RESULT_ROW_HEIGHT * fontScale).toPx()) }
    LaunchedEffect(focused, text, visible) {
        if (focused) snapshotFlow { keyboard.getBottom(density) }.collectLatest { requester.bringIntoView(visible) }
    }
    Column(Modifier.bringIntoViewRequester(requester), verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
        field(Modifier.onSizeChanged { size = it }.onFocusChanged { focused = it.isFocused })
        result()
    }
}

/** 누를 수 있는 회색 둥근 줄. 오른쪽 끝에 화살표를 둔다. */
@Composable
private fun GrayRow(onClick: () -> Unit, modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val spacing = MoneybookTheme.spacing
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = GRAY_ROW_HEIGHT)
            .padding(horizontal = spacing.lg, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        content()
        RowChevron()
    }
}

/** 단계 화면의 큰 질문(예: "어디에 썼나요?"). */
@Composable
fun StepQuestion(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
}

/**
 * 결제수단 한 줄. 고르면 연한 포인트색 바탕 + 테두리 + 체크 표시. [mark]는 앞의 표시([CardMark]나 [InitialBadge]).
 * 묶음은 호출하는 쪽에서 `Modifier.selectableGroup()`으로 감싼다.
 */
@Composable
fun PaymentOptionRow(
    name: String,
    supporting: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    mark: @Composable () -> Unit,
) {
    val spacing = MoneybookTheme.spacing
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .border(if (selected) SELECTED_BORDER else UNSELECTED_BORDER, if (selected) colors.primary else colors.outlineVariant, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = PAYMENT_ROW_HEIGHT)
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        mark()
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
            supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
        if (selected) Icon(painterResource(Res.drawable.ic_check), contentDescription = null, tint = colors.primary)
    }
}

/** 카드 모양 표시. 카드 목록과 같은 색: 신용카드는 포인트 색, 체크카드는 보조 색. */
@Composable
fun CardMark(kind: CardKind, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(width = CARD_MARK_WIDTH, height = CARD_MARK_HEIGHT)
            .background(if (kind == CardKind.CREDIT) colors.primary else colors.tertiary, MaterialTheme.shapes.extraSmall),
    )
}

/**
 * 적은 내용을 모아 보는 목록의 한 줄: 이름, 값, 오른쪽 화살표. 누르면 그 항목을 고친다. [onClick]이 null이면 보기만 한다.
 *
 * @param valueLeading 값 바로 앞에 둘 표시(카테고리 아이콘 등). null이면 값만 보여 준다
 */
@Composable
fun SummaryRow(label: String, value: String, onClick: (() -> Unit)?, valueLeading: (@Composable () -> Unit)? = null) {
    val spacing = MoneybookTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = SUMMARY_ROW_HEIGHT)
            .padding(vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        FormSectionLabel(label)
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.End),
        ) {
            valueLeading?.invoke()
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (onClick != null) RowChevron()
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** [SummaryRow]와 같은 모양이고, 누르면 그 자리에서 아래로 펼쳐지는 줄. */
@Composable
fun ExpandableSummaryRow(label: String, value: String, content: @Composable ColumnScope.() -> Unit) {
    val spacing = MoneybookTheme.spacing
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().revealWhen(expanded)) {
        Row(
            Modifier
                .fillMaxWidth()
                .expandable(expanded) { expanded = !expanded }
                .heightIn(min = SUMMARY_ROW_HEIGHT)
                .padding(vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            FormSectionLabel(label)
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
            ExpandIcon(expanded)
        }
        if (expanded) ExpandedContent(Modifier, content)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** 누르면 다른 화면으로 가는 줄의 오른쪽 화살표. */
@Composable
fun RowChevron() {
    Icon(painterResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val QUICK_ADD_MAN = listOf(1, 5, 10, 100)
private const val MAN = 10_000L
private val RESULT_ROW_HEIGHT = 60.dp
private const val KOREAN_READING_MIN = 10_000L
private val AMOUNT_FONT_SIZE = 36.sp
private val AMOUNT_CURSOR_HEIGHT = 36.dp
private val AMOUNT_MIN_FONT_SIZE = 16.sp
private const val PLACEHOLDER_ALPHA = 0.5f
private const val CURSOR_BLINK_MILLIS = 1_000
private val GRAY_ROW_HEIGHT = 52.dp
private val PAYMENT_ROW_HEIGHT = 68.dp
private val SUMMARY_ROW_HEIGHT = 56.dp
private val CARD_MARK_WIDTH = 40.dp
private val CARD_MARK_HEIGHT = 26.dp
private val SELECTED_BORDER = 2.dp
private val UNSELECTED_BORDER = 1.dp
