package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.ic_lock
import moneybook.shared.generated.resources.unlock_chip
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** 잠긴 유료 기능 옆에 붙는 자물쇠 표시. */
@Composable
fun PaidChip(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val spacing = MoneybookTheme.spacing
    Row(
        modifier.background(colors.primaryContainer, CircleShape).padding(horizontal = spacing.sm, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Icon(painterResource(Res.drawable.ic_lock), contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(LOCK_SIZE))
        Text(
            stringResource(Res.string.unlock_chip),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

private val LOCK_SIZE = 14.dp
