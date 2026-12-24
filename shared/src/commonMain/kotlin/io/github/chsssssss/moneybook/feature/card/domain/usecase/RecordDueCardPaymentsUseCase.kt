package io.github.chsssssss.moneybook.feature.card.domain.usecase

import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.util.IdGenerator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import io.github.chsssssss.moneybook.feature.card.domain.service.CardAutoPaymentPlanner
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * 결제일이 지난 카드 대금 상환을 기록한다(ACCOUNTING_RULES 5.6, ADR-0023). 앱 시작·포그라운드 복귀 때 부르며 멱등이다.
 *
 * - 카드마다 상환 거래 추가와 처리한 결제일 저장을 하나의 DB 트랜잭션으로 묶는다. 그래서 상환을 지워도 다시 만들지 않는다.
 * - 아직 시작하지 않은 카드(업데이트 전에 등록한 카드)는 오늘부터 시작하고 지난 결제일은 채우지 않는다.
 * - 출금 계좌가 비활성이면 건너뛴다. 계좌를 다시 쓰거나 바꾸면 그때 빠진 결제일을 채운다.
 *
 * @return 새로 기록한 상환 개수
 */
class RecordDueCardPaymentsUseCase(
    private val cards: CardRepository,
    private val transactions: TransactionRepository,
    private val accounts: AccountRepository,
    private val runner: TransactionRunner,
    private val ids: IdGenerator,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    suspend operator fun invoke(): Int {
        val today = clock.todayIn(timeZone)
        return cards.getCards().filter { it.needsWork(today) }.sumOf { card ->
            runner.inTransaction { record(card.id, today) }
        }
    }

    private suspend fun record(cardId: String, today: LocalDate): Int {
        val card = cards.findById(cardId)?.takeIf { it.needsWork(today) } ?: return 0
        if (card.autoPaidThrough == null) {
            cards.update(card.copy(autoPaidThrough = today))
            return 0
        }
        val account = card.linkedAccountId?.let { accounts.findById(it) }?.takeIf { it.isActive } ?: return 0
        val plan = CardAutoPaymentPlanner.plan(card, transactions.getByCard(card.id), today) ?: return 0
        val now = clock.now()
        plan.payments.forEach { payment ->
            transactions.insert(
                Transaction.CardPayment(
                    id = ids.newId(),
                    amount = payment.amount,
                    date = payment.date,
                    accountId = account.id,
                    cardId = card.id,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
        cards.update(card.copy(autoPaidThrough = plan.paidThrough))
        return plan.payments.size
    }

    private fun UserCard.needsWork(today: LocalDate): Boolean =
        autoPayment && canAutoPay && (autoPaidThrough == null || CardAutoPaymentPlanner.isDue(this, today))
}
