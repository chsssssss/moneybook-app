package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_add
import org.jetbrains.compose.resources.painterResource

/**
 * 목록 앞에 붙는 첫 글자 배지. 아이콘이 따로 없을 때 이름의 첫 글자로 항목을 구분한다.
 * 장식이라 접근성 읽기에서는 옆의 이름이 대신한다.
 */
@Composable
fun InitialBadge(
    text: String,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    size: Dp = 40.dp,
) {
    Box(
        modifier.size(size).background(MaterialTheme.colorScheme.surfaceContainer, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.take(1),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 목록 행에서 금액을 이름 옆이 아니라 아래 줄에 둘지. 시스템 글씨가 크면 금액이 폭을 다 차지해
 * 이름이 한 글자씩 세로로 쌓이므로 아래로 내린다.
 */
@Composable
fun isAmountBelowText(): Boolean = LocalDensity.current.fontScale >= AMOUNT_BELOW_FONT_SCALE

private const val AMOUNT_BELOW_FONT_SCALE = 1.5f

/** 화면 안 구역 사이의 굵은 연회색 띠. 얇은 줄 대신 면으로 나눈다. */
@Composable
fun SectionBand(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(MoneybookTheme.spacing.sm)
            .background(MaterialTheme.colorScheme.surfaceContainer),
    )
}

/** 구역 제목(회색) + 오른쪽 보조 내용(합계 등). */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val spacing = MoneybookTheme.spacing
    Row(
        modifier.fillMaxWidth().padding(start = spacing.lg, end = spacing.lg, top = spacing.md, bottom = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/**
 * 탭 화면의 추가 버튼. 모든 탭에서 같은 모양(포인트 색 원형, + 아이콘만)으로 쓴다.
 * [label]은 화면에 보이지 않고 스크린 리더가 읽는다(예: "카드 등록").
 */
@Composable
fun AddFab(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, visible: Boolean = true) {
    AnimatedVisibility(visible = visible, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut(), modifier = modifier) {
        FloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(painterResource(Res.drawable.ic_add), contentDescription = label)
        }
    }
}

/** [AddFab] 위에 두는 보조 버튼. 글자만 있는 알약 모양이고 + 버튼과 함께 보이고 숨는다. */
@Composable
fun SecondaryFab(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, visible: Boolean = true) {
    AnimatedVisibility(visible = visible, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut(), modifier = modifier) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.surfaceBright,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * 목록을 아래로 내리는 동안에는 추가 버튼을 숨겨 내용을 가리지 않게 한다.
 * 위로 올리거나, 맨 위·맨 아래에 닿으면 다시 보인다(맨 아래는 목록 아래 여백이 버튼 자리를 비워 둔다).
 */
@Composable
fun rememberFabVisible(listState: LazyListState): Boolean {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var lastIndex = listState.firstVisibleItemIndex
        var lastOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow {
            Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, listState.canScrollForward)
        }.collect { (index, offset, canScrollForward) ->
            val down = index > lastIndex || (index == lastIndex && offset > lastOffset)
            val up = index < lastIndex || (index == lastIndex && offset < lastOffset)
            visible = when {
                index == 0 && offset == 0 -> true
                !canScrollForward -> true
                down -> false
                up -> true
                else -> visible
            }
            lastIndex = index
            lastOffset = offset
        }
    }
    return visible
}
