package io.github.chsssssss.moneybook.feature.ledger.domain.service

import io.github.chsssssss.moneybook.core.util.AmountInput
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/**
 * 글 한 줄에서 날짜와 금액을 뗀 결과.
 *
 * @property text 날짜·금액을 뺀 나머지 글(이름·결제수단·카테고리가 섞여 있다)
 * @property hasPlus 금액 바로 앞에 "+"가 있음(수입)
 */
data class ParsedLine(
    val raw: String,
    val range: IntRange,
    val date: LocalDate,
    val amount: Long?,
    val text: String,
    val hasPlus: Boolean = false,
    val hasSeveralAmounts: Boolean = false,
)

/**
 * 여러 줄 입력을 읽는 순수 함수. 기기 안 규칙만 쓰고, 못 읽은 값은 비워 둔다.
 *
 * - 줄바꿈 또는 앞뒤를 띄운 "/"로 건을 나눈다. 빈 줄은 건너뛴다.
 * - 날짜만 적은 줄은 거래가 아니라 그 아래 줄들의 기본 날짜가 된다.
 * - 연도 없는 날짜·일·요일은 오늘을 포함해 가장 최근의 지난 날짜로 읽는다.
 * - 금액은 정수로만 계산하고(1.5만 = 15,000), 원 단위로 떨어지지 않거나 [AmountInput.MAX_DIGITS]자리를 넘으면 금액으로 보지 않는다.
 */
object EntryLineParser {
    /** [today]: 어제·요일 같은 상대 날짜의 기준. [defaultDate]: 날짜를 적지 않은 줄의 날짜. */
    fun parse(text: String, today: LocalDate, defaultDate: LocalDate): List<ParsedLine> {
        var currentDate = defaultDate
        return split(text).mapNotNull { (raw, range) ->
            val dated = extractDate(raw, today)
            val rest = dated?.rest ?: raw
            val amounts = EntryAmounts.find(rest)
            val amount = EntryAmounts.choose(amounts)
            if (dated != null && clean(rest).isEmpty()) {
                currentDate = dated.date
                return@mapNotNull null
            }
            ParsedLine(
                raw = raw,
                range = range,
                date = dated?.date ?: currentDate,
                amount = amount?.value,
                text = clean(if (amount == null) rest else rest.replaceRange(amount.range, " ")),
                hasPlus = amount?.hasPlus == true,
                hasSeveralAmounts = EntryAmounts.isAmbiguous(amounts),
            )
        }
    }

    /** [range]의 줄을 구분 기호와 함께 지운 글. */
    fun remove(text: String, range: IntRange): String {
        val after = SEPARATOR.find(text, range.last + 1)
        if (after != null) return text.removeRange(range.first, after.range.last + 1).trimStart(' ', '\t')
        val before = SEPARATOR.findAll(text).lastOrNull { it.range.last < range.first }
        return text.substring(0, before?.range?.first ?: 0)
    }

    private fun split(text: String): List<Pair<String, IntRange>> {
        val result = mutableListOf<Pair<String, IntRange>>()
        fun add(start: Int, end: Int) {
            var from = start
            var to = end
            while (from < to && text[from].isWhitespace()) from++
            while (to > from && text[to - 1].isWhitespace()) to--
            if (from < to) result += text.substring(from, to) to (from until to)
        }
        var start = 0
        SEPARATOR.findAll(text).forEach {
            add(start, it.range.first)
            start = it.range.last + 1
        }
        add(start, text.length)
        return result
    }

    private fun clean(text: String): String =
        text.replace(SPACES, " ").trim { it.isWhitespace() || it in TRIMMED }

    private class Dated(val date: LocalDate, val rest: String)

    private fun extractDate(line: String, today: LocalDate): Dated? {
        for (rule in DATE_RULES) {
            for (match in rule.regex.findAll(line)) {
                val date = rule.resolve(match.groupValues, today) ?: continue
                return Dated(date, line.replaceRange(match.range, " "))
            }
        }
        return null
    }

    private class DateRule(pattern: String, val resolve: (List<String>, LocalDate) -> LocalDate?) {
        val regex = Regex("(?:^|\\s)$pattern(?=\\s|$)")
    }

    // 앞에 있는 규칙이 우선이다("3일 전"이 "3일"보다 먼저).
    private val DATE_RULES = listOf(
        DateRule("(\\d{4})[./-](\\d{1,2})[./-](\\d{1,2})\\.?") { g, _ -> dateOrNull(g[1].toInt(), g[2].toInt(), g[3].toInt()) },
        DateRule("(\\d{4})년\\s*(\\d{1,2})월\\s*(\\d{1,2})일") { g, _ -> dateOrNull(g[1].toInt(), g[2].toInt(), g[3].toInt()) },
        DateRule("(\\d{1,2})월\\s*(\\d{1,2})일") { g, today -> latestMonthDay(g[1].toInt(), g[2].toInt(), today) },
        DateRule("(\\d{1,2})[/.](\\d{1,2})\\.?") { g, today -> latestMonthDay(g[1].toInt(), g[2].toInt(), today) },
        DateRule("(\\d{1,3})일\\s*전") { g, today -> today.minus(g[1].toInt(), DateTimeUnit.DAY) },
        DateRule("(?:지난주|저번주|지난 주|저번 주)\\s*([월화수목금토일])요일") { g, today ->
            val monday = today.minus(today.dayOfWeek.isoDayNumber - 1 + DAYS_PER_WEEK, DateTimeUnit.DAY)
            monday.plus(dayOfWeek(g[1]).isoDayNumber - 1, DateTimeUnit.DAY)
        },
        DateRule("([월화수목금토일])요일") { g, today ->
            val back = (today.dayOfWeek.isoDayNumber - dayOfWeek(g[1]).isoDayNumber + DAYS_PER_WEEK) % DAYS_PER_WEEK
            today.minus(back, DateTimeUnit.DAY)
        },
        DateRule("(\\d{1,2})일") { g, today -> latestDay(g[1].toInt(), today) },
        DateRule("오늘") { _, today -> today },
        DateRule("어제") { _, today -> today.minus(1, DateTimeUnit.DAY) },
        DateRule("(?:그제|그저께|엊그제)") { _, today -> today.minus(2, DateTimeUnit.DAY) },
    )

    private fun dayOfWeek(letter: String): DayOfWeek = DayOfWeek.entries["월화수목금토일".indexOf(letter)]

    /** 오늘 또는 그 전의 가장 가까운 [month]월 [day]일. 2월 29일은 지난 윤년까지 찾는다. */
    internal fun latestMonthDay(month: Int, day: Int, today: LocalDate): LocalDate? =
        (0..LEAP_SEARCH_YEARS).firstNotNullOfOrNull { back ->
            dateOrNull(today.year - back, month, day)?.takeIf { it <= today }
        }

    /** 오늘 또는 그 전의 가장 가까운 [day]일. 31일이 없는 달은 건너뛴다. */
    internal fun latestDay(day: Int, today: LocalDate): LocalDate? {
        val firstOfMonth = LocalDate(today.year, today.month, 1)
        return (0..MONTH_SEARCH).firstNotNullOfOrNull { back ->
            val month = firstOfMonth.minus(DatePeriod(months = back))
            dateOrNull(month.year, month.month.number, day)?.takeIf { it <= today }
        }
    }

    internal fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? = LocalDate.parseOrNull(
        "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}",
    )

    private fun LocalDate.Companion.parseOrNull(text: String): LocalDate? =
        try {
            parse(text)
        } catch (_: IllegalArgumentException) {
            null
        }

    private val SEPARATOR = Regex("\\r?\\n|[ \\t]+/(?=\\s|$)")
    private val SPACES = Regex("\\s+")
    private const val TRIMMED = ",.:;-–·+~"
    private const val DAYS_PER_WEEK = 7
    private const val LEAP_SEARCH_YEARS = 8
    private const val MONTH_SEARCH = 2
}

/** 글에서 금액 표현("12,000원", "4천원", "1만2천", "1.5만")을 찾는다. */
internal object EntryAmounts {
    /** @property explicit "원"이나 만·천 같은 단위를 적어 금액이 확실함 */
    class Found(val value: Long, val range: IntRange, val explicit: Boolean, val hasPlus: Boolean)

    fun find(text: String): List<Found> {
        val result = mutableListOf<Found>()
        var index = 0
        while (index < text.length) {
            if (!text[index].isAsciiDigit()) {
                index++
                continue
            }
            val found = if (canStartAt(text, index)) readAt(text, index) else null
            if (found != null) {
                result += found
                index = found.range.last + 1
            } else {
                // 금액이 아닌 숫자 묶음("2잔", "GS25", "12/45")은 통째로 건너뛴다.
                while (index < text.length && (text[index].isAsciiDigit() || text[index] in ",.")) index++
            }
        }
        return result
    }

    /** 단위를 적은 금액이 우선, 없으면 100 이상인 숫자, 그것도 없으면 아무 숫자. 여럿이면 마지막 것. */
    fun choose(found: List<Found>): Found? =
        found.lastOrNull { it.explicit } ?: found.lastOrNull { it.value >= LIKELY_AMOUNT } ?: found.lastOrNull()

    fun isAmbiguous(found: List<Found>): Boolean {
        val explicit = found.count { it.explicit }
        return explicit > 1 || (explicit == 0 && found.count { it.value >= LIKELY_AMOUNT } > 1)
    }

    private fun canStartAt(text: String, index: Int): Boolean {
        val before = text.getOrNull(index - 1) ?: return true
        if (before in "./," || before in 'a'..'z' || before in 'A'..'Z') return false
        // "02-1234"의 1234는 금액이 아니다. "-5000"의 5000은 금액이다.
        if (before == '-') return text.getOrNull(index - 2)?.isAsciiDigit() != true
        // "2만5천잔"처럼 읽지 못한 묶음의 뒷부분("5천")만 떼어 금액으로 읽지 않는다.
        return !(before in UNIT_LETTERS && text.getOrNull(index - 2)?.let { it.isAsciiDigit() || it in UNIT_LETTERS } == true)
    }

    private fun readAt(text: String, start: Int): Found? {
        var total = 0L
        var end = start
        var smallestUnit = Long.MAX_VALUE
        while (true) {
            // 앞 단위 뒤에는 한 칸 띄어도 이어 읽는다("1만 2천").
            val from = if (end > start && text.getOrNull(end) == ' ') end + 1 else end
            val term = readTerm(text, from) ?: break
            // 뒤 단위는 앞 단위보다 작아야 하고("1만 2천"), 값도 앞 단위를 넘지 않아야 한다.
            if (end > start && (term.unit >= smallestUnit || term.value >= smallestUnit)) break
            // "3만5천5백"의 가운데처럼 더 작은 단위가 바로 이어지면 계속 읽는다.
            val continues = term.unit > 1L && text.getOrNull(term.end)?.isAsciiDigit() == true
            if (end > start && !continues && !endsCleanly(text, term.end)) break
            if (term.value > MAX_VALUE - total) return null
            total += term.value
            end = term.end
            smallestUnit = term.unit
            if (term.unit == 1L) break
        }
        if (end == start || total <= 0 || !endsCleanly(text, end)) return null
        val won = wonEnd(text, end)
        var signAt = start - 1
        while (signAt >= 0 && text[signAt] == ' ') signAt--
        val sign = text.getOrNull(signAt)?.takeIf { it == '+' || it == '-' }
        return Found(
            value = total,
            range = (if (sign != null) signAt else start)..<(won ?: end),
            explicit = won != null || smallestUnit > 1L,
            hasPlus = sign == '+',
        )
    }

    private class Term(val value: Long, val unit: Long, val end: Int)

    private fun readTerm(text: String, start: Int): Term? {
        var index = start
        while (text.getOrNull(index)?.let { it.isAsciiDigit() || it == ',' } == true) index++
        // "9000," 처럼 끝에 붙은 쉼표는 숫자가 아니다.
        while (index > start && text[index - 1] == ',') index--
        val whole = text.substring(start, index)
        if (whole.isEmpty() || !isGrouped(whole)) return null
        val number = AmountInput.parse(whole) ?: return null
        var fraction = ""
        if (text.getOrNull(index) == '.' && text.getOrNull(index + 1)?.isAsciiDigit() == true) {
            var fractionEnd = index + 1
            while (text.getOrNull(fractionEnd)?.isAsciiDigit() == true) fractionEnd++
            fraction = text.substring(index + 1, fractionEnd)
            index = fractionEnd
        }
        val unit = UNITS.firstOrNull { text.startsWith(it.first, index) }
        val scale = unit?.second ?: 1L
        if (number > MAX_VALUE / scale) return null
        var value = number * scale
        if (fraction.isNotEmpty()) {
            // 소수는 단위와 함께일 때만, 원 단위로 나누어떨어질 때만 받는다.
            if (unit == null || fraction.length > MAX_FRACTION_DIGITS) return null
            var divisor = 1L
            repeat(fraction.length) { divisor *= 10 }
            val scaled = fraction.toLong() * scale
            if (scaled % divisor != 0L) return null
            value += scaled / divisor
        }
        return Term(value, scale, index + (unit?.first?.length ?: 0))
    }

    /** 쉼표가 없거나 세 자리마다 바르게 찍혔는지. */
    private fun isGrouped(digits: String): Boolean {
        val groups = digits.split(',')
        return groups.size == 1 || (groups.first().length in 1..3 && groups.drop(1).all { it.length == 3 })
    }

    private fun wonEnd(text: String, end: Int): Int? = when {
        text.startsWith(WON, end) -> end + 1
        // "12000 원"은 붙여 읽되 "12000 원피스"는 읽지 않는다.
        text.startsWith(" $WON", end) && text.getOrNull(end + 2)?.isLetterOrDigit() != true -> end + 2
        else -> null
    }

    /** 숫자 뒤에 "잔", "개" 같은 다른 단위가 붙어 있으면 금액이 아니다. */
    private fun endsCleanly(text: String, end: Int): Boolean {
        val next = text.getOrNull(end) ?: return true
        if (next == WON[0]) return true
        if (next in "/-%") return false
        if (next == '.' && text.getOrNull(end + 1)?.isAsciiDigit() == true) return false
        return !next.isLetterOrDigit()
    }

    private fun Char.isAsciiDigit() = this in '0'..'9'

    private const val WON = "원"
    private const val LIKELY_AMOUNT = 100L
    private const val MAX_FRACTION_DIGITS = 8
    private val MAX_VALUE = "9".repeat(AmountInput.MAX_DIGITS).toLong()
    private const val UNIT_LETTERS = "억만천백십"
    private val UNITS = listOf(
        "천만" to 10_000_000L,
        "백만" to 1_000_000L,
        "십만" to 100_000L,
        "억" to 100_000_000L,
        "만" to 10_000L,
        "천" to 1_000L,
        "백" to 100L,
    )
}
