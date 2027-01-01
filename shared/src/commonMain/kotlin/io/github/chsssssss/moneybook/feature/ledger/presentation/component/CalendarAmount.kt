package io.github.chsssssss.moneybook.feature.ledger.presentation.component

import io.github.chsssssss.moneybook.core.util.MoneyFormatter

/** 달력 칸의 수입: 들어온 돈이라 "+". */
internal fun calendarIncome(amount: Long): String = signed(amount)

/** 달력 칸의 지출(환불을 뺀 값): 나간 돈이라 "-". 환불이 더 큰 날은 돌려받은 돈이라 "+". */
internal fun calendarExpense(amount: Long): String = signed(-amount)

/** 날짜 제목 옆의 지출 합계. 색으로 지출임을 알 수 있어 부호를 빼고, 환불이 더 큰 날만 달력처럼 "+"를 붙인다. */
internal fun dayExpense(amount: Long): String =
    if (amount < 0) MoneyFormatter.format(-amount, MoneyFormatter.SignStyle.ALWAYS) else MoneyFormatter.format(amount)

private fun signed(amount: Long): String = if (amount > 0) "+" + MoneyFormatter.formatCompact(amount) else MoneyFormatter.formatCompact(amount)
