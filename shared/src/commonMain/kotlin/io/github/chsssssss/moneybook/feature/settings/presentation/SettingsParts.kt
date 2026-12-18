package io.github.chsssssss.moneybook.feature.settings.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import io.github.chsssssss.moneybook.core.designsystem.theme.MoneybookTheme

/** 설정 구역 제목(회색 바탕 위 작은 회색 글씨). */
@Composable
internal fun SettingsSectionHeader(text: String) {
    val spacing = MoneybookTheme.spacing
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = spacing.xl, end = spacing.xl, top = spacing.lg, bottom = spacing.sm),
    )
}

/** 설정 항목 묶음: 회색 바탕 위 흰 둥근 상자(통계 화면 카드와 같은 짜임). */
@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val spacing = MoneybookTheme.spacing
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg)
            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.large)
            .padding(vertical = spacing.xs),
        content = content,
    )
}

/** 설정 항목 제목 글씨. */
@Composable
internal fun SettingsItemTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), modifier = modifier)
}
