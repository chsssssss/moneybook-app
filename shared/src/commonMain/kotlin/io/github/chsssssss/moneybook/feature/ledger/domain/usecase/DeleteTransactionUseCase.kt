package io.github.chsssssss.moneybook.feature.ledger.domain.usecase

import io.github.chsssssss.moneybook.core.model.TransactionValidator
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.LinkedScheduleReleaser
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.TransactionRepository

sealed interface DeleteTransactionResult {
    data object Deleted : DeleteTransactionResult
    data object NotFound : DeleteTransactionResult

    /** 환불이 연결된 거래. 환불부터 삭제해야 한다. */
    data class HasRefunds(val refundedAmount: Long) : DeleteTransactionResult
}

/** 거래를 지운다. 정기 거래로 확정된 거래면 그 예정 거래를 PENDING으로 되돌린다(같은 트랜잭션). */
class DeleteTransactionUseCase(
    private val transactions: TransactionRepository,
    private val runner: TransactionRunner,
    private val linkedSchedules: LinkedScheduleReleaser = LinkedScheduleReleaser.None,
) {
    suspend operator fun invoke(id: String): DeleteTransactionResult = runner.inTransaction {
        if (transactions.findById(id) == null) return@inTransaction DeleteTransactionResult.NotFound
        val refunded = transactions.refundTotal(id)
        if (!TransactionValidator.canDelete(refunded)) return@inTransaction DeleteTransactionResult.HasRefunds(refunded)
        linkedSchedules.release(id)
        transactions.delete(id)
        DeleteTransactionResult.Deleted
    }
}
