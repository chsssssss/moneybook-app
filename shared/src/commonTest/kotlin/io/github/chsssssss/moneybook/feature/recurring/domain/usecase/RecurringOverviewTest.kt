package io.github.chsssssss.moneybook.feature.recurring.domain.usecase

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrenceFrequency
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurrencePattern
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringKind
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringRule
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RecurringTarget
import io.github.chsssssss.moneybook.feature.recurring.domain.model.RuleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduleStatus
import io.github.chsssssss.moneybook.feature.recurring.domain.model.ScheduledTransaction
import io.github.chsssssss.moneybook.testing.LedgerFixtures.T0
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class RecurringOverviewTest {
    private val today = LocalDate(2026, 12, 17)

    private fun rule(id: String, name: String, status: RuleStatus = RuleStatus.ACTIVE) = RecurringRule(
        id = id,
        name = name,
        kind = RecurringKind.SUBSCRIPTION,
        target = RecurringTarget.Expense(PaymentMethod.Account("bank"), "c"),
        amount = 10_000,
        isVariableAmount = false,
        pattern = RecurrencePattern(RecurrenceFrequency.MONTHLY, 1, LocalDate(2026, 1, 1), null),
        autoConfirm = false,
        status = status,
        createdAt = T0,
        updatedAt = T0,
    )

    private fun schedule(ruleId: String, date: LocalDate, amount: Long = 10_000, status: ScheduleStatus = ScheduleStatus.PENDING) =
        ScheduledTransaction(
            id = "$ruleId-$date",
            ruleId = ruleId,
            occurrenceIndex = date.month.ordinal,
            date = date,
            amount = amount,
            status = status,
            createdAt = T0,
            updatedAt = T0,
        )

    @Test
    fun upcomingIsSortedByDateWithDaysUntil() {
        val overview = RecurringOverview.of(
            rules = listOf(rule("a", "월세"), rule("b", "음악"), rule("c", "통신비")),
            schedules = listOf(
                schedule("a", LocalDate(2026, 12, 25), amount = 500_000),
                schedule("b", LocalDate(2026, 12, 17)),
                schedule("c", LocalDate(2026, 12, 20)),
            ),
            today = today,
        )
        assertEquals(listOf("b", "c", "a"), overview.upcoming.map { it.summary.rule.id })
        assertEquals(listOf(0, 3, 8), overview.upcoming.map { it.daysUntil })
        assertEquals(500_000L, overview.upcoming.last().amount)
    }

    @Test
    fun upcomingSkipsInactiveRulesSettledAndFarOccurrences() {
        val overview = RecurringOverview.of(
            rules = listOf(rule("a", "월세"), rule("p", "멈춤", RuleStatus.PAUSED), rule("f", "연회비"), rule("d", "끝남")),
            schedules = listOf(
                schedule("a", LocalDate(2026, 12, 18), status = ScheduleStatus.CONFIRMED),
                schedule("a", LocalDate(2027, 1, 16)), // 오늘 + 30일: 포함
                schedule("p", LocalDate(2026, 12, 19)),
                schedule("f", LocalDate(2027, 1, 17)), // 오늘 + 31일: 제외
                schedule("d", LocalDate(2026, 12, 10)), // 지난 회차는 '확인 필요'로 따로 센다
            ),
            today = today,
        )
        assertEquals(listOf("a"), overview.upcoming.map { it.summary.rule.id })
        assertEquals(RecurringOverview.UPCOMING_DAYS, overview.upcoming.single().daysUntil)
        assertEquals(1, overview.overdueCount)
        assertEquals(listOf("d"), overview.overdue.map { it.rule.id })
    }

    @Test
    fun overdueListsOldestFirstAndSkipsSettled() {
        val overview = RecurringOverview.of(
            rules = listOf(rule("a", "월세"), rule("b", "음악")),
            schedules = listOf(
                schedule("a", LocalDate(2026, 12, 1)),
                schedule("b", LocalDate(2026, 11, 20)),
                schedule("b", LocalDate(2026, 12, 2), status = ScheduleStatus.SKIPPED),
                schedule("a", LocalDate(2026, 12, 17)), // 오늘은 아직 지나지 않음
            ),
            today = today,
        )
        assertEquals(
            listOf(LocalDate(2026, 11, 20), LocalDate(2026, 12, 1)),
            overview.overdue.map { it.schedule.date },
        )
        assertEquals(overview.overdueCount, overview.overdue.size)
    }
}
