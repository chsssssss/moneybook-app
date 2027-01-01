package io.github.chsssssss.moneybook.feature.card.domain.usecase

import io.github.chsssssss.moneybook.core.datetime.CurrentDate
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.model.PerformanceTag
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.card.domain.model.BillingStatement
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformance
import io.github.chsssssss.moneybook.feature.card.domain.model.CardPerformanceSettings
import io.github.chsssssss.moneybook.feature.card.domain.model.PerformancePeriod
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.model.shift
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import io.github.chsssssss.moneybook.feature.card.domain.service.CardBillingCalculator
import io.github.chsssssss.moneybook.feature.card.domain.service.CardPerformanceComparison
import io.github.chsssssss.moneybook.feature.card.domain.service.CardPerformanceEngine
import io.github.chsssssss.moneybook.feature.card.domain.service.CardPerformanceInput
import io.github.chsssssss.moneybook.feature.card.domain.service.PlannedCardSpend
import io.github.chsssssss.moneybook.feature.card.domain.service.cardIdOrNull
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.ObserveScheduledPeriodUseCase
import io.github.chsssssss.moneybook.feature.recurring.domain.usecase.PendingSchedule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/**
 * 카드 목록 한 줄(명세 8.3).
 *
 * @property performance 전월·이번 달 실적(예정 인정 실적 포함). 정책이 없으면 미확인으로 계산된다.
 * @property unpaidAmount 신용카드 미상환 총액(오늘까지의 확정 거래). 체크카드는 null.
 * @property nextStatement 다음 결제일의 예상 청구(이미 갚은 금액 제외). 이용기간을 넣지 않은 신용카드와 체크카드는 null.
 */
data class CardStatus(
    val card: UserCard,
    val performance: CardPerformanceComparison,
    val unpaidAmount: Long?,
    val nextStatement: BillingStatement?,
)

/**
 * 카드 상세(명세 8.4).
 *
 * @property selected [CardDetail]을 요청한 달의 실적.
 * @property transactions 이 카드의 확정 거래(지출·환불·대금 상환), 날짜 내림차순.
 * @property planned 이 카드로 결제할 예정 거래, 날짜 오름차순.
 */
data class CardDetail(
    val status: CardStatus,
    val selected: CardPerformance,
    val settings: CardPerformanceSettings,
    val transactions: List<Transaction>,
    val planned: List<PendingSchedule>,
)

/** 카드별 실적·미상환·예상 청구 계산. 계산은 도메인 엔진이 하고 여기서는 입력만 모은다. */
internal object CardStatusAssembler {

    fun cardTransactions(cardId: String, transactions: List<Transaction>): List<Transaction> =
        transactions.filter { it.cardIdOrNull() == cardId }

    /** 이 카드로 결제할 예정 지출. 예정된 카드 대금 상환은 실적·청구 대상이 아니므로 뺀다. */
    fun plannedFor(cardId: String, entries: List<PendingSchedule>): List<PendingSchedule> =
        entries.filter { (it.preview as? Transaction.Expense)?.payment?.cardIdOrNull() == cardId }

    fun input(
        card: UserCard,
        settings: CardPerformanceSettings,
        cardTransactions: List<Transaction>,
        planned: List<PendingSchedule>,
        tags: Map<String, PerformanceTag>,
    ) =
        CardPerformanceInput(
            cardId = card.id,
            transactions = cardTransactions,
            tags = tags,
            planned = planned.map { PlannedCardSpend(it.schedule.id, it.schedule.date, it.schedule.amount) },
            policies = settings.policies,
            adjustments = settings.adjustments.map { it.toEngine() },
        )

    fun status(
        card: UserCard,
        settings: CardPerformanceSettings,
        cardTransactions: List<Transaction>,
        planned: List<PendingSchedule>,
        tags: Map<String, PerformanceTag>,
        today: LocalDate,
    ): CardStatus {
        val input = input(card, settings, cardTransactions, planned, tags)
        val isCredit = card.kind == CardKind.CREDIT
        val unpaid = if (isCredit) {
            CardBillingCalculator.unpaidAmount(card.id, cardTransactions, today)
        } else {
            null
        }
        val statement = card.billingCycle?.takeIf { isCredit }?.let { cycle ->
            CardBillingCalculator.upcomingStatement(card.id, cycle.nextBilledPeriod(today), cardTransactions, input.planned, today)
        }
        return CardStatus(card, CardPerformanceEngine.previousAndCurrent(input, today), unpaid, statement)
    }

    /** 예정 거래를 읽을 범위: [from] 달 1일 ~ 오늘이 속한 달부터 3개월 뒤 말일(다음 결제 이용기간을 덮는다). */
    fun scheduleWindow(today: LocalDate, from: YearMonth): ClosedRange<LocalDate> {
        val end = PerformancePeriod(YearMonth(today.year, today.month).shift(PLANNED_MONTHS_AHEAD)).endInclusive
        return PerformancePeriod(from).start..end
    }

    private const val PLANNED_MONTHS_AHEAD = 3
}

private fun Transaction.cardIdOrNull(): String? = when (this) {
    is Transaction.Expense -> payment.cardIdOrNull()
    is Transaction.Refund -> payment.cardIdOrNull()
    is Transaction.CardPayment -> cardId
    is Transaction.Income, is Transaction.Transfer, is Transaction.BalanceAdjustment -> null
}

/** 카드 목록(명세 8.3): 비활성 카드를 포함한 전체 카드의 상태, 정렬 순서대로. */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveCardOverviewUseCase(
    private val cards: CardRepository,
    private val transactions: TransactionRepository,
    private val scheduled: ObserveScheduledPeriodUseCase,
    private val currentDate: CurrentDate,
) {
    operator fun invoke(): Flow<List<CardStatus>> = currentDate.today.flatMapLatest(::statuses)

    private fun statuses(today: LocalDate): Flow<List<CardStatus>> {
        val window = CardStatusAssembler.scheduleWindow(today, PerformancePeriod.containing(today).previous().month)
        return combine(
            cards.observeCards(),
            cards.observePerformanceSettings(),
            transactions.observeAll(),
            scheduled(window.start, window.endInclusive),
            transactions.observePerformanceTags(),
        ) { cardList, settings, all, period, tags ->
            cardList.map { card ->
                CardStatusAssembler.status(
                    card = card,
                    settings = settings[card.id] ?: CardPerformanceSettings(),
                    cardTransactions = CardStatusAssembler.cardTransactions(card.id, all),
                    planned = CardStatusAssembler.plannedFor(card.id, period.entries),
                    tags = tags,
                    today = today,
                )
            }
        }
    }
}

/** 카드 상세(명세 8.4). [month]는 월별 실적 조회 달. 카드가 없으면 null. */
@OptIn(ExperimentalCoroutinesApi::class)
class ObserveCardDetailUseCase(
    private val cards: CardRepository,
    private val transactions: TransactionRepository,
    private val scheduled: ObserveScheduledPeriodUseCase,
    private val currentDate: CurrentDate,
) {
    operator fun invoke(cardId: String, month: YearMonth): Flow<CardDetail?> =
        currentDate.today.flatMapLatest { today -> detail(cardId, month, today) }

    private fun detail(cardId: String, month: YearMonth, today: LocalDate): Flow<CardDetail?> {
        val previous = PerformancePeriod.containing(today).previous().month
        val window = CardStatusAssembler.scheduleWindow(today, minOf(previous, month))
        val end = maxOf(window.endInclusive, PerformancePeriod(month).endInclusive)
        return combine(
            cards.observeCards(),
            cards.observePerformanceSettings(),
            transactions.observeAll(),
            scheduled(window.start, end),
            transactions.observePerformanceTags(),
        ) { cardList, settings, all, period, tags ->
            val card = cardList.firstOrNull { it.id == cardId } ?: return@combine null
            val cardSettings = settings[card.id] ?: CardPerformanceSettings()
            val cardTransactions = CardStatusAssembler.cardTransactions(card.id, all)
            val planned = CardStatusAssembler.plannedFor(card.id, period.entries)
            val status = CardStatusAssembler.status(card, cardSettings, cardTransactions, planned, tags, today)
            val input = CardStatusAssembler.input(card, cardSettings, cardTransactions, planned, tags)
            CardDetail(
                status = status,
                selected = CardPerformanceEngine.calculate(input, PerformancePeriod(month)),
                settings = cardSettings,
                transactions = cardTransactions.sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.createdAt }),
                planned = planned,
            )
        }
    }
}
