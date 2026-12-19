package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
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
 * 탭 화면의 추가 버튼. 모든 탭에서 같은 모양(포인트 색, + 아이콘과 글자)으로 쓴다.
 */
@Composable
fun AddFab(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(painterResource(Res.drawable.ic_add), contentDescription = null) },
        text = { Text(label, style = MaterialTheme.typography.titleSmall) },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier,
    )
}
