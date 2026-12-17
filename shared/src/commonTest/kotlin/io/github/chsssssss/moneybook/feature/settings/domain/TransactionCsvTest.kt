package io.github.chsssssss.moneybook.feature.settings.domain

import io.github.chsssssss.moneybook.core.model.AdjustmentDirection
import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TransactionType
import io.github.chsssssss.moneybook.feature.settings.domain.service.CsvLabels
import io.github.chsssssss.moneybook.feature.settings.domain.service.CsvNames
import io.github.chsssssss.moneybook.feature.settings.domain.service.TransactionCsv
import io.github.chsssssss.moneybook.testing.LedgerFixtures.adjustment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.cardPayment
import io.github.chsssssss.moneybook.testing.LedgerFixtures.expense
import io.github.chsssssss.moneybook.testing.LedgerFixtures.income
import io.github.chsssssss.moneybook.testing.LedgerFixtures.refund
import io.github.chsssssss.moneybook.testing.LedgerFixtures.transfer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class TransactionCsvTest {
    private val labels = CsvLabels(
        header = listOf("날짜", "유형", "금액", "카테고리", "계좌·카드", "받는 계좌·카드", "내용", "메모"),
        types = mapOf(
            TransactionType.INCOME to "수입",
            TransactionType.EXPENSE to "지출",
            TransactionType.TRANSFER to "이체",
            TransactionType.REFUND to "환불",
            TransactionType.CARD_PAYMENT to "카드 대금",
            TransactionType.BALANCE_ADJUSTMENT to "잔액 보정",
        ),
        increase = "증가",
        decrease = "감소",
    )
    private val names = CsvNames(
        accounts = mapOf("bank" to "월급통장", "save" to "적금"),
        categories = mapOf("food" to "식비", "salary" to "급여"),
        cards = mapOf("credit" to "생활카드"),
    )
    private val d1 = LocalDate(2026, 12, 1)
    private val d2 = LocalDate(2026, 12, 2)

    private fun lines(csv: String) = csv.removePrefix(TransactionCsv.BOM).removeSuffix("\r\n").split("\r\n")

    @Test
    fun everyTypeMapsToColumns() {
        val lunch = expense(PaymentMethod.CreditCard("credit"), 12_000, d1, id = "e")
        val csv = TransactionCsv.write(
            listOf(
                income("bank", 3_000_000, d1, id = "i"),
                lunch,
                refund(lunch, 2_000, d2, id = "r"),
                transfer("bank", "save", 500_000, d2, id = "t"),
                cardPayment("bank", "credit", 10_000, d2, id = "c"),
                adjustment("bank", AdjustmentDirection.DECREASE, 300, d2, id = "a"),
            ),
            names,
            labels,
        )
        assertTrue(csv.startsWith(TransactionCsv.BOM))
        assertEquals(
            listOf(
                "날짜,유형,금액,카테고리,계좌·카드,받는 계좌·카드,내용,메모",
                "2026-12-01,지출,12000,식비,생활카드,,,",
                "2026-12-01,수입,3000000,급여,월급통장,,,",
                "2026-12-02,잔액 보정(감소),300,,월급통장,,,",
                "2026-12-02,카드 대금,10000,,월급통장,생활카드,,",
                "2026-12-02,환불,2000,식비,생활카드,,,",
                "2026-12-02,이체,500000,,월급통장,적금,,",
            ),
            lines(csv),
        )
    }

    @Test
    fun checkCardShowsCardAndUnknownIdsStayAsIds() {
        val csv = TransactionCsv.write(
            listOf(expense(PaymentMethod.CheckCard("check-1", "bank"), 5_000, d1, categoryId = "gone", id = "x")),
            names,
            labels,
        )
        assertEquals("2026-12-01,지출,5000,gone,check-1,,,", lines(csv)[1])
    }

    @Test
    fun textCellsAreQuotedAndFormulasNeutralized() {
        val tx = expense(PaymentMethod.Account("bank"), 1_000, d1, id = "q").copy(
            description = "=HYPERLINK(\"x\")",
            memo = "점심, \"김밥\"\n두 줄",
        )
        val row = lines(TransactionCsv.write(listOf(tx), names, labels))[1]
        assertEquals("2026-12-01,지출,1000,식비,월급통장,,\"'=HYPERLINK(\"\"x\"\")\",\"점심, \"\"김밥\"\"\n두 줄\"", row)
        val plus = expense(PaymentMethod.Account("bank"), 1_000, d1, id = "p").copy(memo = "+82", description = "@sum")
        assertEquals("2026-12-01,지출,1000,식비,월급통장,,'@sum,'+82", lines(TransactionCsv.write(listOf(plus), names, labels))[1])
    }

    @Test
    fun emptyLedgerHasHeaderOnly() {
        assertEquals(1, lines(TransactionCsv.write(emptyList(), names, labels)).size)
    }

    @Test
    fun headerMustHaveEightColumns() {
        assertFailsWith<IllegalArgumentException> {
            TransactionCsv.write(emptyList(), names, labels.copy(header = labels.header.drop(1)))
        }
    }
}
