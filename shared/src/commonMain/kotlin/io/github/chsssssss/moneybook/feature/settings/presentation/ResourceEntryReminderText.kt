package io.github.chsssssss.moneybook.feature.settings.presentation

import io.github.chsssssss.moneybook.feature.settings.domain.model.EntryReminderText
import io.github.chsssssss.moneybook.feature.settings.domain.repository.EntryReminderTextProvider
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.reminder_body
import moneybook.shared.generated.resources.reminder_title
import moneybook.shared.generated.resources.settings_reminder
import org.jetbrains.compose.resources.getString

/** 기록 알림 문구를 Compose 리소스(한국어)에서 읽는다. */
class ResourceEntryReminderText : EntryReminderTextProvider {
    override suspend fun text(): EntryReminderText = EntryReminderText(
        title = getString(Res.string.reminder_title),
        body = getString(Res.string.reminder_body),
        channelName = getString(Res.string.settings_reminder),
    )
}
