package io.github.chsssssss.moneybook.core.designsystem.component

import androidx.compose.runtime.Composable
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import moneybook.shared.generated.resources.Res
import moneybook.shared.generated.resources.date_full
import moneybook.shared.generated.resources.date_month_day
import moneybook.shared.generated.resources.weekday_fri
import moneybook.shared.generated.resources.weekday_mon
import moneybook.shared.generated.resources.weekday_sat
import moneybook.shared.generated.resources.weekday_sun
import moneybook.shared.generated.resources.weekday_thu
import moneybook.shared.generated.resources.weekday_tue
import moneybook.shared.generated.resources.weekday_wed
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** "2026년 12월 16일 (수)" */
@Composable
fun fullDateLabel(date: LocalDate): String =
    stringResource(Res.string.date_full, date.year, date.month.number, date.day, stringResource(date.dayOfWeek.shortLabel))

/** "12월 16일 (수)" */
@Composable
fun monthDayLabel(date: LocalDate): String =
    stringResource(Res.string.date_month_day, date.month.number, date.day, stringResource(date.dayOfWeek.shortLabel))

val DayOfWeek.shortLabel: StringResource
    get() = when (this) {
        DayOfWeek.MONDAY -> Res.string.weekday_mon
        DayOfWeek.TUESDAY -> Res.string.weekday_tue
        DayOfWeek.WEDNESDAY -> Res.string.weekday_wed
        DayOfWeek.THURSDAY -> Res.string.weekday_thu
        DayOfWeek.FRIDAY -> Res.string.weekday_fri
        DayOfWeek.SATURDAY -> Res.string.weekday_sat
        DayOfWeek.SUNDAY -> Res.string.weekday_sun
    }
