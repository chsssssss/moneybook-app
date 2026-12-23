package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.util.AmountInput
import io.github.chsssssss.moneybook.core.util.MoneyFormatter
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureLine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number

/** 캡처에서 찾은 거래 1건. [date]·[name]을 못 읽었으면 null·빈 글이다. */
data class CaptureEntry(val date: LocalDate?, val name: String, val amount: Long, val isIncome: Boolean)

/** @property cancelledCount 취소 표시가 있어 뺀 건수 */
data class CaptureReading(val entries: List<CaptureEntry>, val cancelledCount: Int) {
    val undatedCount: Int get() = entries.count { it.date == null }

    /**
     * 여러 줄 입력 칸에 넣을 글(한 줄 = 한 건). [EntryLineParser]가 같은 값으로 다시 읽는다.
     * 날짜를 못 읽은 건은 날짜를 적지 않는다.
     */
    fun toEntryText(today: LocalDate): String = entries.joinToString("\n") { entry ->
        listOfNotNull(
            entry.date?.let { dateText(it, today) },
            entry.name.ifEmpty { null },
            (if (entry.isIncome) "+" else "") + MoneyFormatter.format(entry.amount),
        ).joinToString(" ")
    }

    private fun dateText(date: LocalDate, today: LocalDate): String {
        val monthDay = "${date.month.number}/${date.day}"
        // 연도 없는 날짜는 가장 최근의 지난 날짜로 읽히므로, 그것과 다르면 연도까지 적는다.
        return if (date <= today && date > today.minus(1, DateTimeUnit.YEAR)) monthDay else "${date.year}/$monthDay"
    }
}

/**
 * 결제 내역 캡처의 글자를 거래로 묶는 순수 함수. 글자 위치만 쓰고, 못 읽은 값은 추측하지 않는다.
 *
 * - "원"·"₩"가 붙었거나 천 단위 쉼표가 있는 숫자를 금액으로 보고, 금액 하나를 거래 1건으로 만든다.
 *   쉼표와 "원"을 모두 못 읽은 숫자는 다른 금액들과 같은 세로줄에 있을 때만 금액으로 본다.
 * - 잔액·합계·이용금액 같은 말이 붙은 금액과, 거래 금액 바로 아래의 이름 없는 금액(잔액)은 거래가 아니다.
 * - 이름은 금액과 같은 높이의 글, 없으면 가까이 있는 글 중 맨 위 것. 같은 높이에 가게 아이콘의 글자 하나뿐이면 그 위의 글이 이름이다.
 * - 날짜만 있는 줄은 아래 거래들의 날짜(머리글)이고, 바로 위 거래에 더 가까우면 그 거래의 날짜다.
 * - 취소 표시가 있는 거래는 빼고 건수만 센다.
 */
object CaptureReader {
    fun read(lines: List<CaptureLine>, today: LocalDate): CaptureReading {
        val rows = toRows(restoreAmountColumn(lines), today)
        val items = findItems(rows)
        if (items.isEmpty()) return CaptureReading(emptyList(), 0)
        assignDetails(rows, items)
        val (cancelled, kept) = items.partition { it.isCancelled }
        return CaptureReading(kept.map { it.toEntry() }, cancelled.size)
    }

    /** 같은 높이에 있는 글 묶음. */
    private class Row(
        val top: Int,
        val bottom: Int,
        val amount: Amount?,
        val date: LocalDate?,
        val hasTime: Boolean,
        /** 금액·날짜·시각과 "일시불" 같은 말을 뺀 나머지 글. */
        val name: String,
        val tokens: List<String>,
    ) {
        val height: Int get() = maxOf(bottom - top, 1)
        val isDateOnly: Boolean get() = date != null && amount == null && name.isEmpty()

        fun gapTo(other: Row): Int = maxOf(other.top - bottom, top - other.bottom, 0)
    }

    private class Amount(val value: Long, val sign: Char?)

    private class Item(val row: Row, val amount: Amount, val headerDate: LocalDate?) {
        val details = mutableListOf<Row>()
        private val all get() = details + row
        val isCancelled: Boolean get() = all.any { row -> row.tokens.any { CANCEL in it } }

        fun toEntry() = CaptureEntry(
            date = row.date ?: details.firstNotNullOfOrNull { it.date } ?: headerDate,
            name = name(),
            amount = amount.value,
            isIncome = amount.sign == '+' || (amount.sign == null && all.any { DEPOSIT in it.tokens }),
        )

        private fun name(): String {
            val named = details.filter { it.name.isNotEmpty() }.sortedBy { it.top }
            return when (row.name.length) {
                0 -> named.firstOrNull()?.name.orEmpty()
                1 -> named.firstOrNull { it.top < row.top && it.name.length > 1 }?.name ?: row.name
                else -> row.name
            }
        }
    }

    /** "4,500원"을 "4500"으로 읽은 칸을 되살린다. 금액 세로줄은 확실한 금액이 둘 이상일 때만 정한다. */
    private fun restoreAmountColumn(lines: List<CaptureLine>): List<CaptureLine> {
        val amounts = lines.filter { CaptureAmounts.isOnlyAmount(it.text) }
        if (amounts.size < 2) return lines
        val left = amounts.minOf { it.left }
        val right = amounts.maxOf { it.right }
        return lines.map { line ->
            val inColumn = line.left >= left - line.height && line.right <= right + line.height
            if (inColumn && BARE_AMOUNT.matches(line.text.trim())) line.copy(text = line.text.trim() + "원") else line
        }
    }

    private fun toRows(lines: List<CaptureLine>, today: LocalDate): List<Row> {
        val groups = mutableListOf<MutableList<CaptureLine>>()
        lines.filter { it.text.isNotBlank() }.sortedBy { it.top + it.bottom }.forEach { line ->
            val group = groups.lastOrNull()?.takeIf { row -> row.any { isSameHeight(it, line) } }
            if (group != null) group += line else groups += mutableListOf(line)
        }
        var month: LocalDate? = null
        return groups.map { group ->
            val row = toRow(group.sortedBy { it.left }, today, month)
            // "2026년 11월" 같은 제목 아래의 "22일"은 그 달의 22일이다.
            MONTH_TITLE.find(row.tokens.joinToString(" "))?.let { month = monthOf(it, today) ?: month }
            row
        }
    }

    private fun isSameHeight(a: CaptureLine, b: CaptureLine): Boolean {
        val distance = (a.top + a.bottom) - (b.top + b.bottom)
        return (if (distance < 0) -distance else distance) < minOf(a.height, b.height)
    }

    private fun toRow(cells: List<CaptureLine>, today: LocalDate, month: LocalDate?): Row {
        var amount: Amount? = null
        var date: LocalDate? = null
        var hasTime = false
        val names = mutableListOf<String>()
        val tokens = mutableListOf<String>()
        cells.forEach { cell ->
            var rest = cell.text.replace(SYMBOLS, " ")
            CaptureAmounts.find(rest)?.let { found ->
                // 한 높이에 금액이 둘이면 오른쪽 것을 쓴다. 왼쪽은 이름 쪽에 붙은 안내일 때가 많다.
                amount = Amount(found.value, found.sign)
                rest = rest.replaceRange(found.range, " ")
            }
            rest = rest.replace(TIME) {
                hasTime = true
                " "
            }
            CaptureDates.find(rest, today, month)?.let { found ->
                date = date ?: found.date
                rest = found.rest
            }
            val words = rest.split(' ').filter { it.isNotEmpty() }
            tokens += words
            val name = words.filterNot { NOISE.matches(it) || CANCEL in it }.joinToString(" ").trim { it in EDGE_SYMBOLS }
            if (name.any { it.isLetterOrDigit() }) names += name
        }
        // 가게 아이콘 안의 글자 하나("스")는 옆에 다른 이름이 있으면 버린다.
        val name = names.filter { it.length > 1 }.ifEmpty { names }.joinToString(" ")
        return Row(cells.minOf { it.top }, cells.maxOf { it.bottom }, amount, date, hasTime, name, tokens)
    }

    private fun findItems(rows: List<Row>): List<Item> {
        val items = mutableListOf<Item>()
        var headerDate: LocalDate? = null
        rows.forEachIndexed { index, row ->
            if (isHeaderDate(rows, index, items.lastOrNull())) headerDate = row.date
            val amount = row.amount ?: return@forEachIndexed
            // "12월 이용금액 500,000원", "잔액 30,000원", "12월 22일 화요일 45,300원"(그날 합계)
            if (row.tokens.any(::isTotalLabel) || isDayTotal(row)) return@forEachIndexed
            if (isBalanceBelow(row, amount, rows.getOrNull(index - 1), items.lastOrNull())) return@forEachIndexed
            items += Item(row, amount, headerDate)
        }
        return items
    }

    private fun isHeaderDate(rows: List<Row>, index: Int, previous: Item?): Boolean {
        val row = rows[index]
        if (isDayTotal(row)) return true
        if (!row.isDateOnly || row.hasTime) return false
        val above = rows.getOrNull(index - 1)
        val below = rows.getOrNull(index + 1) ?: return false
        return previous == null || above == null || row.gapTo(above) >= row.gapTo(below)
    }

    private fun isDayTotal(row: Row): Boolean =
        row.amount != null && row.date != null && !row.hasTime && row.name.isEmpty() && row.tokens.any { it == CaptureDates.HEADER_MARK }

    /** 은행 앱은 거래 금액 바로 아래에 거래 뒤 잔액을 아무 말 없이 적기도 한다. */
    private fun isBalanceBelow(row: Row, amount: Amount, above: Row?, previous: Item?): Boolean =
        previous != null && above === previous.row && row.name.isEmpty() && amount.sign == null &&
            above.name.isNotEmpty() && row.gapTo(above) <= above.height * NEAR

    /** 금액이 없는 줄을 가장 가까운 거래에 붙인다. 거리가 같으면 위 거래의 것이다. */
    private fun assignDetails(rows: List<Row>, items: List<Item>) {
        val headers = rows.indices.filter { index ->
            isHeaderDate(rows, index, items.lastOrNull { it.row.top < rows[index].top })
        }.mapTo(HashSet()) { rows[it] }
        rows.filter { row -> items.none { it.row === row } && row !in headers && row.tokens.none(::isTotalLabel) }.forEach { row ->
            val nearest = items.minBy { row.gapTo(it.row) }
            if (row.gapTo(nearest.row) <= nearest.row.height * NEAR) nearest.details += row
        }
    }

    private fun isTotalLabel(token: String): Boolean = token in TOTAL_WORDS || TOTAL_ENDINGS.any { token.endsWith(it) }

    private fun monthOf(match: MatchResult, today: LocalDate): LocalDate? {
        val month = match.groupValues[2].toInt()
        if (month !in 1..12) return null
        val year = match.groupValues[1].toIntOrNull() ?: if (month <= today.month.number) today.year else today.year - 1
        return LocalDate(year, month, 1)
    }

    private const val CANCEL = "취소"
    private const val DEPOSIT = "입금"
    private const val NEAR = 2
    private const val EDGE_SYMBOLS = " ,.:;-–−()[]/"
    private val BARE_AMOUNT = Regex("[+\\-–−]?[1-9]\\d{2,6}")
    private val SYMBOLS = Regex("[·ㆍ•∙|>›〉▾▼∨\\s]+")
    private val TIME = Regex("(?:(?:오전|오후)\\s*)?\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b")
    private val MONTH_TITLE = Regex("^(?:(\\d{4})년 )?(\\d{1,2})월(?: |$)")
    private val NOISE = Regex(
        "일시불|할부|\\d{1,2}개월|승인|승인완료|결제|결제완료|사용|이용|국내|국내결제|본인|가족|신용|체크|출금|입금|완료|" +
            "[월화수목금토일]요일|.*내역|${CaptureDates.HEADER_MARK}",
    )
    private val TOTAL_WORDS = setOf("누적", "총", "적립", "할인", "포인트", "한도")
    private val TOTAL_ENDINGS = listOf("잔액", "합계", "금액", "총액", "한도")
}

/** 캡처의 금액. 여러 줄 입력과 달리 전화번호·승인번호가 섞이므로 "원"·"₩"·천 단위 쉼표 중 하나가 있어야 한다. */
private object CaptureAmounts {
    class Found(val value: Long, val sign: Char?, val range: IntRange)

    fun find(text: String): Found? = PATTERN.findAll(text).mapNotNull(::toFound).lastOrNull { found ->
        // "GS25,000원"처럼 다른 글자나 숫자에 붙은 숫자는 금액의 일부일 수 있어 읽지 않는다.
        val before = text.getOrNull(found.range.first - 1)
        found.sign != null || before == null || !(before.isLetterOrDigit() || before in ".,-")
    }

    fun isOnlyAmount(text: String): Boolean = find(text)?.let { text.removeRange(it.range).isBlank() } == true

    private fun toFound(match: MatchResult): Found? {
        val (sign, won, digits, tail) = match.destructured
        val unit = tail.takeIf { it == "원" }.orEmpty()
        val grouped = digits.any { it in ",." }
        // "28,900%"·"16,800l": "원"을 비슷한 모양으로 잘못 읽은 것. 천 단위 쉼표가 있을 때만 받는다.
        if (tail.isNotEmpty() && unit.isEmpty() && ',' !in digits) return null
        // 마침표는 쉼표를 잘못 읽은 것일 수 있다. 원화에는 소수가 없으므로 "원"이 붙었을 때만 쉼표로 본다.
        if ('.' in digits && unit.isEmpty()) return null
        if (won.isEmpty() && unit.isEmpty() && !grouped) return null
        val value = AmountInput.parse(digits.filter { it in '0'..'9' })?.takeIf { it > 0 } ?: return null
        // 앞의 빈칸은 금액이 아니다. 남겨 두면 바로 앞 글자를 잘못 본다("동네김밥 500원").
        val start = match.range.first + match.value.indexOfFirst { it != ' ' }
        return Found(value, sign.firstOrNull()?.let { if (it == '+') '+' else '-' }, start..match.range.last)
    }

    private val PATTERN = Regex("([+\\-–−]?) ?([₩￦]?) ?(\\d{1,3}(?:[,.] ?\\d{3})+(?!\\d)|\\d+) ?(원|[%lI!](?=\\s|$)|)(?![\\p{L}\\d:.,/%-])")
}

/** 캡처의 날짜. 글 전체가 날짜일 때만 "오늘"·"22일" 같은 짧은 표현을 받는다. */
private object CaptureDates {
    /** 요일이 붙은 날짜는 목록의 머리글이라는 표시로 남긴다. */
    const val HEADER_MARK = "\u0001"

    class Found(val date: LocalDate, val rest: String)

    fun find(text: String, today: LocalDate, month: LocalDate?): Found? {
        val weekday = WEEKDAY.find(text)
        val plain = if (weekday == null) text else text.replaceRange(weekday.range, " ")
        val mark = if (weekday == null) " " else " $HEADER_MARK "
        FULL.find(plain)?.let { match ->
            val (year, m, d) = match.destructured
            val fullYear = if (year.length == 2) "20$year" else year
            EntryLineParser.dateOrNull(fullYear.toInt(), m.toInt(), d.toInt())?.let { return Found(it, plain.replaceRange(match.range, mark)) }
        }
        (MONTH_DAY.find(plain) ?: NUMERIC.find(plain))?.let { match ->
            val (m, d) = match.destructured
            val date = month?.takeIf { it.month.number == m.toInt() }?.let { EntryLineParser.dateOrNull(it.year, m.toInt(), d.toInt()) }
                ?: EntryLineParser.latestMonthDay(m.toInt(), d.toInt(), today)
            if (date != null) return Found(date, plain.replaceRange(match.range, mark))
        }
        val word = plain.trim()
        val date = when {
            word == "오늘" -> today
            word == "어제" -> today.minus(1, DateTimeUnit.DAY)
            DAY.matches(word) -> word.dropLast(1).toInt().let { day ->
                if (month != null) EntryLineParser.dateOrNull(month.year, month.month.number, day) else EntryLineParser.latestDay(day, today)
            }
            else -> null
        }
        return date?.let { Found(it, mark) }
    }

    private val WEEKDAY = Regex("\\(?[월화수목금토일]요일\\)?|\\([월화수목금토일]\\)")
    private val FULL = Regex("(?:^|\\s)(\\d{4}|\\d{2})(?:[./-]|년) ?(\\d{1,2})(?:[./-]|월) ?(\\d{1,2})(?:일|\\.)?(?=\\s|$)")
    private val MONTH_DAY = Regex("(?:^|\\s)(\\d{1,2})월 ?(\\d{1,2})일(?=\\s|$)")
    private val NUMERIC = Regex("(?:^|\\s)(\\d{1,2})[./-](\\d{1,2})\\.?(?=\\s|$)")
    private val DAY = Regex("\\d{1,2}일")
}
