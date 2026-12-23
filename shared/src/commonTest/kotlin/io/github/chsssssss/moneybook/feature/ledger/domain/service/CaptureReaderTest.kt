package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

/** 가상의 결제 내역 배치. 위치는 글자 높이 20을 기준으로 한다. */
class CaptureReaderTest {
    private val today = LocalDate(2026, 12, 23)

    private fun left(text: String, top: Int, height: Int = 20) = CaptureLine(text, 20, top, 20 + text.length * 15, top + height)
    private fun right(text: String, top: Int, height: Int = 20) = CaptureLine(text, 300 - text.length * 10, top, 300, top + height)
    private fun read(vararg lines: CaptureLine) = CaptureReader.read(lines.toList(), today)
    private fun text(vararg lines: CaptureLine) = read(*lines).toEntryText(today)

    @Test
    fun cardAppListWithDateHeaders() {
        val reading = read(
            left("9:41", 0),
            left("이용내역", 40),
            left("12월 이용금액", 70), right("171,640원", 70),
            left("12월 22일 화요일", 130, 16),
            left("동네김밥", 160), right("8,500원", 160), left("12:41 · 일시불", 184, 14),
            left("모퉁이카페", 220), right("4,800원", 222), left("13:05 · 일시불", 244, 14),
            left("12월 20일 일요일", 290, 16),
            left("푸른마트 상암점", 320), right("126,340원", 320), left("17:48 · 3개월", 344, 14),
        )
        assertEquals("12/22 동네김밥 8,500원\n12/22 모퉁이카페 4,800원\n12/20 푸른마트 상암점 126,340원", reading.toEntryText(today))
        assertEquals(0, reading.undatedCount)
    }

    @Test
    fun cancelledPaymentIsLeftOutAndCounted() {
        val reading = read(
            left("12월 22일 화요일", 0, 16),
            left("동네김밥", 30), right("8,500원", 30), left("12:41 · 일시불", 54, 14),
            left("한빛문고", 90), right("-32,000원", 90), left("09:10 · 승인취소", 114, 14),
        )
        assertEquals("12/22 동네김밥 8,500원", reading.toEntryText(today))
        assertEquals(1, reading.cancelledCount)
    }

    @Test
    fun onlyCancelledPaymentsGiveNoEntries() {
        val reading = read(left("한빛문고", 0), right("32,000원", 0), left("취소완료", 24, 14))
        assertTrue(reading.entries.isEmpty())
        assertEquals(1, reading.cancelledCount)
    }

    @Test
    fun dateUnderEachPaymentBelongsToThatPayment() {
        assertEquals(
            "12/22 동네김밥 8,500원\n12/21 모퉁이카페 4,800원",
            text(
                left("동네김밥", 0), right("8,500원", 0), left("2026.12.22", 24, 14),
                left("모퉁이카페", 70), right("4,800원", 70), left("2026.12.21", 94, 14),
            ),
        )
        assertEquals(
            "12/22 동네김밥 8,500원\n12/21 모퉁이카페 4,800원",
            text(
                left("동네김밥", 0), right("8,500원", 0), left("12.22(화) 12:41", 24, 14),
                left("모퉁이카페", 70), right("4,800원", 70), left("12.21(월) 13:05", 94, 14),
            ),
        )
    }

    @Test
    fun paymentAboveFirstHeaderHasNoDate() {
        val reading = read(
            left("동네김밥", 0), right("8,500원", 0),
            left("12월 21일 월요일", 60, 16),
            left("모퉁이카페", 86), right("4,800원", 86),
        )
        assertEquals("동네김밥 8,500원\n12/21 모퉁이카페 4,800원", reading.toEntryText(today))
        assertEquals(1, reading.undatedCount)
    }

    @Test
    fun amountCenteredBetweenNameAndDetail() {
        assertEquals(
            "12/22 동네김밥 8,500원\n12/22 모퉁이카페 4,800원",
            text(
                left("12월 22일 화요일", 0, 16),
                left("동네김밥", 40), right("8,500원", 52), left("12:41 일시불", 66, 14),
                left("모퉁이카페", 110), right("4,800원", 122), left("13:05 일시불", 136, 14),
            ),
        )
    }

    @Test
    fun bankListSkipsBalanceAndKeepsDeposit() {
        assertEquals(
            "12/22 동네김밥 8,500원\n12/22 홍길동 +50,000원",
            text(
                left("12월 22일 화요일", 0, 16),
                left("동네김밥", 30), right("-8,500원", 30), left("12:41", 54, 14), right("1,234,567원", 54, 14),
                left("홍길동", 90), right("+50,000원", 90), left("11:20", 114, 14), right("잔액 1,243,067원", 114, 14),
            ),
        )
        assertEquals("홍길동 +50,000원", text(left("홍길동", 0), right("50,000원", 0), left("입금 11:20", 24, 14)))
    }

    @Test
    fun dayTotalInHeaderIsNotPayment() {
        assertEquals(
            "12/22 동네김밥 8,500원",
            text(left("12월 22일 화요일", 0, 16), right("8,500원", 0, 16), left("동네김밥", 30), right("8,500원", 30)),
        )
    }

    @Test
    fun iconLettersAndMissingNames() {
        assertEquals(
            "동네김밥 8,500원",
            text(CaptureLine("동", 0, 0, 15, 20), left("동네김밥", 2), right("8,500원", 0)),
        )
        // 이름을 못 읽어도 금액은 남긴다.
        assertEquals("8,500원", text(right("8,500원", 0)))
    }

    @Test
    fun amountsNeedWonOrGrouping() {
        assertTrue(read(left("승인번호 12345678", 0), left("고객센터 1588-1234", 30), left("85%", 60)).entries.isEmpty())
        assertEquals("동네김밥 8,500원", text(left("동네김밥", 0), right("8.500원", 0)))
        assertEquals("동네김밥 8,500원", text(left("동네김밥", 0), right("₩8,500", 0)))
        assertEquals("동네김밥 500원", text(left("동네김밥 500원", 0)))
        assertTrue(read(left("동네김밥", 0), right("0원", 0)).entries.isEmpty())
    }

    @Test
    fun monthTitleAndRelativeHeaders() {
        assertEquals(
            "11/22 동네김밥 8,500원",
            text(left("2026년 11월", 0), left("22일 일요일", 60, 16), left("동네김밥", 90), right("8,500원", 90)),
        )
        assertEquals(
            "12/22 동네김밥 8,500원",
            text(left("어제", 0, 16), left("동네김밥", 30), right("8,500원", 30)),
        )
    }

    @Test
    fun datesOutsideLastYearKeepTheirYear() {
        val line = read(left("동네김밥", 0), right("8,500원", 0), left("2024.02.29 12:41", 24, 14)).toEntryText(today)
        assertEquals("2024/2/29 동네김밥 8,500원", line)
        assertEquals(LocalDate(2024, 2, 29), EntryLineParser.parse(line, today, today).single().date)
        // 없는 날짜는 읽지 않는다.
        assertEquals(1, read(left("동네김밥", 0), right("8,500원", 0), left("2026.02.29 12:41", 24, 14)).undatedCount)
    }

    @Test
    fun entryTextIsReadBackWithSameValues() {
        val reading = read(
            left("12월 22일 화요일", 0, 16),
            left("GS25 상암점", 30), right("3,200원", 30),
            left("홍길동", 70), right("+50,000원", 70),
        )
        val parsed = EntryLineParser.parse(reading.toEntryText(today), today, today)
        assertEquals(listOf("GS25 상암점", "홍길동"), parsed.map { it.text })
        assertEquals(listOf<Long?>(3_200, 50_000), parsed.map { it.amount })
        assertEquals(listOf(false, true), parsed.map { it.hasPlus })
    }

    /** ML Kit이 가상 결제 내역(흰 배경)에서 실제로 돌려준 글과 위치. "원"을 빠뜨리거나 "%"·"l"로 읽는다. */
    @Test
    fun misreadWonIsStillAmount() {
        val reading = read(
            CaptureLine("6:20", 74, 50, 159, 82),
            CaptureLine("이용내역", 68, 161, 288, 230),
            CaptureLine("12월 22일 화요일", 52, 315, 329, 355),
            CaptureLine("스타벅스 강남점", 67, 415, 365, 459),
            CaptureLine("13:20 | 신용카드", 68, 477, 322, 518),
            CaptureLine("쿠팡", 65, 777, 145, 822),
            CaptureLine("21:05 | 신용카드", 68, 841, 321, 882),
            CaptureLine("12월 21일 월요일", 68, 976, 322, 1011),
            CaptureLine("교보문고", 67, 1074, 229, 1117),
            CaptureLine("12:10 | 신용카드", 68, 1140, 313, 1175),
            CaptureLine("올리브영", 66, 1438, 227, 1480),
            CaptureLine("취소 | 신용카드", 67, 1499, 297, 1542),
            CaptureLine("4,500", 936, 442, 1099, 487),
            CaptureLine("28,900%", 909, 804, 1097, 851),
            CaptureLine("16,800l", 918, 1101, 1100, 1147),
            CaptureLine("-23,000", 893, 1463, 1101, 1512),
        )
        assertEquals(
            "12/22 스타벅스 강남점 4,500원\n12/22 쿠팡 28,900원\n12/21 교보문고 16,800원",
            reading.toEntryText(today),
        )
        assertEquals(1, reading.cancelledCount)
    }

    /** ML Kit이 가상 결제 내역(다크 모드, 가게 아이콘)에서 실제로 돌려준 글과 위치. */
    @Test
    fun iconLetterBesideCenteredAmountIsNotName() {
        assertEquals(
            "12/22 스타벅스 강남점 4,500원\n12/22 GS25 역삼점 3,200원\n12/22 쿠팡 28,900원",
            text(
                CaptureLine("12월 22일 화요일", 68, 317, 329, 352),
                CaptureLine("스", 110, 449, 143, 484),
                CaptureLine("G", 112, 640, 139, 671),
                CaptureLine("쿠", 79, 820, 155, 865),
                CaptureLine("스타벅스 강남점", 222, 419, 519, 461),
                CaptureLine("13:20 | 신용카드", 224, 485, 478, 520),
                CaptureLine("GS25 역삼점", 224, 608, 460, 652),
                CaptureLine("18:42 | 신용카드", 224, 674, 477, 709),
                CaptureLine("쿠팡", 223, 797, 303, 841),
                CaptureLine("21:05 | 신용카드", 224, 861, 477, 900),
                CaptureLine("4500", 948, 445, 1067, 489),
                CaptureLine("3,200", 939, 634, 1098, 680),
                CaptureLine("28,900", 927, 823, 1069, 870),
            ),
        )
        // 이름이 원래 한 글자면 아래쪽 안내 글로 바꾸지 않는다.
        assertEquals("짚 8,500원", text(left("짚", 0), right("8,500원", 0), left("카카오페이", 24, 14)))
    }

    @Test
    fun bareNumberIsAmountOnlyInAmountColumn() {
        // 금액 세로줄 밖의 승인번호, 세로줄을 정할 수 없는 숫자는 금액이 아니다.
        val reading = read(
            left("동네김밥", 0), right("8,500원", 0), left("123456", 24, 14),
            left("모퉁이카페", 70), right("4,800원", 70),
        )
        assertEquals(listOf(8_500L, 4_800L), reading.entries.map { it.amount })
        assertTrue(read(left("동네김밥", 0), right("8500", 0)).entries.isEmpty())
        assertTrue(read(left("할인율", 0), right("85%", 0)).entries.isEmpty())
    }

    @Test
    fun emptyCaptureHasNoEntries() = assertTrue(read().entries.isEmpty())
}
