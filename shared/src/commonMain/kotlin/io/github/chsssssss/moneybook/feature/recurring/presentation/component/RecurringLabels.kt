package io.github.chsssssss.moneybook.feature.recurring.presentation.component

import androidx.compose.runtime.Composable
import io.github.chsssssss.moneybook.core.designsystem.component.shortLabel
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.recurring_day_of_month
import moneybook.shared.generated.resources.recurring_every_day
import moneybook.shared.generated.resources.recurring_every_month
import moneybook.shared.generated.resources.recurring_every_n_days
import moneybook.shared.generated.resources.recurring_every_n_months
import moneybook.shared.generated.resources.recurring_every_n_weeks
import moneybook.shared.generated.resources.recurring_every_n_years
import moneybook.shared.generated.resources.recurring_every_week
import moneybook.shared.generated.resources.recurring_every_year
import moneybook.shared.generated.resources.recurring_frequency_daily
import moneybook.shared.generated.resources.recurring_frequency_monthly
import moneybook.shared.generated.resources.recurring_frequency_weekly
import moneybook.shared.generated.resources.recurring_frequency_yearly
import moneybook.shared.generated.resources.recurring_kind_fixed_expense
import moneybook.shared.generated.resources.recurring_kind_income
import moneybook.shared.generated.resources.recurring_kind_other
import moneybook.shared.generated.resources.recurring_kind_subscription
import moneybook.shared.generated.resources.recurring_kind_transfer
import moneybook.shared.generated.resources.recurring_month_and_day
import moneybook.shared.generated.resources.recurring_unit_day
import moneybook.shared.generated.resources.recurring_unit_month
import moneybook.shared.generated.resources.recurring_unit_week
import moneybook.shared.generated.resources.recurring_unit_year
import moneybook.shared.generated.resources.recurring_weekday
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

val RecurringKind.label: StringResource
    get() = when (this) {
        RecurringKind.INCOME -> Res.string.recurring_kind_income
        RecurringKind.FIXED_EXPENSE -> Res.string.recurring_kind_fixed_expense
        RecurringKind.SUBSCRIPTION -> Res.string.recurring_kind_subscription
        RecurringKind.TRANSFER -> Res.string.recurring_kind_transfer
        RecurringKind.OTHER -> Res.string.recurring_kind_other
    }

val RecurrenceFrequency.label: StringResource
    get() = when (this) {
        RecurrenceFrequency.DAILY -> Res.string.recurring_frequency_daily
        RecurrenceFrequency.WEEKLY -> Res.string.recurring_frequency_weekly
        RecurrenceFrequency.MONTHLY -> Res.string.recurring_frequency_monthly
        RecurrenceFrequency.YEARLY -> Res.string.recurring_frequency_yearly
    }

/** 예: "매월", "2주마다". */
@Composable
fun patternLabel(pattern: RecurrencePattern): String {
    val n = pattern.interval
    return when (pattern.frequency) {
        RecurrenceFrequency.DAILY ->
            if (n == 1) stringResource(Res.string.recurring_every_day) else stringResource(Res.string.recurring_every_n_days, n)
        RecurrenceFrequency.WEEKLY ->
            if (n == 1) stringResource(Res.string.recurring_every_week) else stringResource(Res.string.recurring_every_n_weeks, n)
        RecurrenceFrequency.MONTHLY ->
            if (n == 1) stringResource(Res.string.recurring_every_month) else stringResource(Res.string.recurring_every_n_months, n)
        RecurrenceFrequency.YEARLY ->
            if (n == 1) stringResource(Res.string.recurring_every_year) else stringResource(Res.string.recurring_every_n_years, n)
    }
}

/** 반복 일정을 날짜까지 풀어 쓴 말. 예: "매월 25일", "2주마다 금요일", "매년 12월 25일", "3일마다". */
@Composable
fun scheduleLabel(pattern: RecurrencePattern): String {
    val start = pattern.startDate
    val day = when (pattern.frequency) {
        RecurrenceFrequency.DAILY -> null
        RecurrenceFrequency.WEEKLY -> stringResource(Res.string.recurring_weekday, stringResource(start.dayOfWeek.shortLabel))
        RecurrenceFrequency.MONTHLY -> stringResource(Res.string.recurring_day_of_month, start.day)
        RecurrenceFrequency.YEARLY -> stringResource(Res.string.recurring_month_and_day, start.month.number, start.day)
    }
    return listOfNotNull(patternLabel(pattern), day).joinToString(" ")
}

/** "직접 정하기"의 단위: 일, 주, 개월, 년. */
val RecurrenceFrequency.unitLabel: StringResource
    get() = when (this) {
        RecurrenceFrequency.DAILY -> Res.string.recurring_unit_day
        RecurrenceFrequency.WEEKLY -> Res.string.recurring_unit_week
        RecurrenceFrequency.MONTHLY -> Res.string.recurring_unit_month
        RecurrenceFrequency.YEARLY -> Res.string.recurring_unit_year
    }
