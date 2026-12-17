package io.github.chsssssss.moneybook.feature.settings.domain.service

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.core.model.TransactionType

/** CSV 머리글과 유형 이름(화면 언어 리소스에서 채운다). [header]는 [TransactionCsv.COLUMN_COUNT]개. */
data class CsvLabels(
    val header: List<String>,
    val types: Map<TransactionType, String>,
    val increase: String,
    val decrease: String,
)

/** 이름을 찾을 때 쓰는 표. 없는 ID는 ID 그대로 적는다. */
data class CsvNames(
    val accounts: Map<String, String>,
    val categories: Map<String, String>,
    val cards: Map<String, String>,
)

/**
 * 확정 거래를 CSV(RFC 4180)로 만든다. 열: 날짜, 유형, 금액, 카테고리, 계좌·카드, 상대 계좌·카드, 내용, 메모.
 *
 * - 금액은 항상 양수(원). 방향은 유형 열이 정한다. 잔액 보정은 유형 뒤에 증가·감소를 붙인다.
 * - 계좌·카드: 수입·보정 = 계좌, 지출·환불 = 결제한 카드 또는 계좌, 이체 = 보낸 계좌, 카드 대금 = 출금 계좌.
 *   상대: 이체 = 받은 계좌, 카드 대금 = 카드.
 * - 날짜 오름차순, 같은 날은 생성 순. 엑셀에서 한글이 깨지지 않게 UTF-8 BOM을 앞에 붙인다. 줄 끝은 CRLF.
 * - `=`, `+`, `-`, `@`, 탭, CR로 시작하는 글자 칸은 앞에 `'`를 붙여 스프레드시트 수식으로 실행되지 않게 한다.
 */
object TransactionCsv {
    const val COLUMN_COUNT: Int = 8
    const val BOM: String = "\uFEFF"

    fun write(transactions: List<Transaction>, names: CsvNames, labels: CsvLabels): String {
        require(labels.header.size == COLUMN_COUNT) { "header must have $COLUMN_COUNT columns" }
        val lines = buildList {
            add(labels.header.joinToString(",") { text(it) })
            transactions.sortedWith(compareBy({ it.date }, { it.createdAt }, { it.id })).forEach { tx ->
                add(row(tx, names, labels).joinToString(","))
            }
        }
        return BOM + lines.joinToString("\r\n", postfix = "\r\n")
    }

    private fun row(tx: Transaction, names: CsvNames, labels: CsvLabels): List<String> {
        val type = labels.types[tx.type] ?: tx.type.name
        val cells = when (tx) {
            is Transaction.Income -> Cells(type, names.category(tx.categoryId), names.account(tx.accountId), "")
            is Transaction.Expense -> Cells(type, names.category(tx.categoryId), names.payment(tx.payment), "")
            is Transaction.Refund -> Cells(type, names.category(tx.categoryId), names.payment(tx.payment), "")
            is Transaction.Transfer -> Cells(type, "", names.account(tx.fromAccountId), names.account(tx.toAccountId))
            is Transaction.CardPayment -> Cells(type, "", names.account(tx.accountId), names.card(tx.cardId))
            is Transaction.BalanceAdjustment -> {
                val direction = when (tx.direction) {
                    AdjustmentDirection.INCREASE -> labels.increase
                    AdjustmentDirection.DECREASE -> labels.decrease
                }
                Cells("$type($direction)", "", names.account(tx.accountId), "")
            }
        }
        return listOf(
            tx.date.toString(),
            text(cells.type),
            tx.amount.toString(),
            text(cells.category),
            text(cells.source),
            text(cells.target),
            text(tx.description),
            text(tx.memo),
        )
    }

    private data class Cells(val type: String, val category: String, val source: String, val target: String)

    private fun CsvNames.account(id: String) = accounts[id] ?: id

    private fun CsvNames.category(id: String) = categories[id] ?: id

    private fun CsvNames.card(id: String) = cards[id] ?: id

    private fun CsvNames.payment(payment: PaymentMethod) = when (payment) {
        is PaymentMethod.Account -> account(payment.accountId)
        is PaymentMethod.CheckCard -> card(payment.cardId)
        is PaymentMethod.CreditCard -> card(payment.cardId)
    }

    /** 글자 칸: 수식 방지 후 쉼표·따옴표·줄바꿈이 있으면 큰따옴표로 감싼다. */
    private fun text(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in FORMULA_PREFIXES) "'$value" else value
        val needsQuotes = safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')
}
