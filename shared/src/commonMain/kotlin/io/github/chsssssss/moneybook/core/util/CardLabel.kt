package io.github.chsssssss.moneybook.core.util

/**
 * 카드 이름 옆에 종류("체크카드"·"신용카드")를 덧붙일지 정한다.
 *
 * 이름이 이미 종류로 끝나면(기본 카드 "체크카드", "샘플 체크카드" 등) 덧붙이면 "체크카드 · 체크카드"처럼
 * 같은 말이 두 번 나오므로 false를 돌려준다. 앞뒤 공백은 무시한다.
 */
fun shouldAppendCardKind(name: String, kindLabel: String): Boolean {
    val label = kindLabel.trim()
    if (label.isEmpty()) return false
    return !name.trim().endsWith(label)
}
