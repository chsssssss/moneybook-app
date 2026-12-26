package io.github.chsssssss.moneybook.feature.yearend.domain

import io.github.chsssssss.moneybook.core.model.PaymentMethod
import io.github.chsssssss.moneybook.core.model.TaxTreatment
import io.github.chsssssss.moneybook.core.model.TaxTreatment.CULTURE
import io.github.chsssssss.moneybook.core.model.TaxTreatment.EXCLUDE
import io.github.chsssssss.moneybook.core.model.TaxTreatment.GENERAL
import io.github.chsssssss.moneybook.core.model.TaxTreatment.MONTHLY_RENT
import io.github.chsssssss.moneybook.core.model.TaxTreatment.PUBLIC_TRANSPORT
import io.github.chsssssss.moneybook.core.model.TaxTreatment.TRADITIONAL_MARKET
import io.github.chsssssss.moneybook.core.model.Transaction
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess.ByWord
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess.Remembered
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeGuess.Unsure
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeHistory
import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeSuggester
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

class TaxPurposeSuggesterTest {
    private val card = PaymentMethod.CreditCard("visa")
    private val cash = PaymentMethod.Account("cash")

    private fun suggest(description: String, rule: TaxTreatment? = null, vararg past: Transaction) =
        TaxPurposeSuggester.suggest(description, rule, TaxPurposeHistory.from(past.toList()))

    /** 입력 시각만 [at]으로 다르고 거래 날짜는 같다. */
    private fun past(description: String, treatment: TaxTreatment, at: Long = 0, payment: PaymentMethod = card) =
        Transaction.Expense(
            id = "$description-$at",
            amount = 1_000,
            date = LocalDate(2026, 12, 1),
            payment = payment,
            categoryId = "etc",
            description = description,
            createdAt = Instant.fromEpochMilliseconds(at),
            updatedAt = Instant.fromEpochMilliseconds(at),
            taxTreatment = treatment,
        )

    @Test
    fun wordsDecideTransportAndCulture() {
        assertEquals(ByWord(PUBLIC_TRANSPORT, "버스"), suggest("시외버스 예매"))
        assertEquals(ByWord(PUBLIC_TRANSPORT, "ktx"), suggest("KTX 부산"))
        assertEquals(ByWord(CULTURE, "교보문고"), suggest("교보문고 강남점"))
        assertEquals(ByWord(CULTURE, "책"), suggest("쿠팡 책"))
    }

    @Test
    fun lookAlikesStayGeneral() {
        listOf("택시", "버스 택시", "영화 팝콘", "전기차 충전", "관광버스", "쿠팡이츠").forEach {
            assertEquals(GENERAL, suggest(it)?.treatment, it)
        }
        assertNull(suggest("책상"))
        assertNull(suggest("시장조사"))
    }

    @Test
    fun unknownOrEmptyDescriptionHasNoGuess() {
        assertNull(suggest(""))
        assertNull(suggest("   "))
        assertNull(suggest("점심"))
    }

    @Test
    fun ambiguousDescriptionIsAsked() {
        assertEquals(Unsure(GENERAL), suggest("쿠팡"))
        assertEquals(Unsure(GENERAL), suggest("헬스장"))
        assertEquals(Unsure(TRADITIONAL_MARKET), suggest("중앙시장"))
    }

    @Test
    fun categoryRuleSilencesQuestionsButNotWords() {
        assertNull(suggest("쿠팡", CULTURE))
        assertEquals(ByWord(GENERAL, "택시"), suggest("택시", PUBLIC_TRANSPORT))
        assertEquals(Unsure(GENERAL), suggest("쿠팡", TaxTreatment.AUTO))
    }

    @Test
    fun nonUsageCategoryRuleBeatsWords() {
        assertNull(suggest("영화", EXCLUDE))
        assertNull(suggest("버스", MONTHLY_RENT))
    }

    @Test
    fun rememberedChoiceBeatsWordsAndIgnoresSpacing() {
        assertEquals(Remembered(GENERAL), suggest("교보 문고", null, past("교보문고", GENERAL)))
        assertEquals(Remembered(TRADITIONAL_MARKET), suggest("중앙시장", null, past("중앙시장", TRADITIONAL_MARKET)))
    }

    @Test
    fun latestEntryWinsRegardlessOfListOrder() {
        assertEquals(Remembered(CULTURE), suggest("모임", null, past("모임", CULTURE, at = 2), past("모임", GENERAL, at = 1)))
    }

    @Test
    fun varyingShopRemembersOnlyGeneral() {
        assertEquals(Remembered(GENERAL), suggest("쿠팡", null, past("쿠팡", GENERAL)))
        assertEquals(Unsure(GENERAL), suggest("쿠팡", null, past("쿠팡", CULTURE)))
    }

    @Test
    fun autoAndCashExclusionAreNotRemembered() {
        assertNull(suggest("모임", null, past("모임", TaxTreatment.AUTO)))
        assertNull(suggest("모임", null, past("모임", EXCLUDE, payment = cash)))
        assertEquals(Remembered(EXCLUDE), suggest("모임", null, past("모임", EXCLUDE)))
    }
}
