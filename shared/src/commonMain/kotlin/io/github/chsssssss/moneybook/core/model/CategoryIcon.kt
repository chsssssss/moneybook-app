package io.github.chsssssss.moneybook.core.model

/**
 * 카테고리 아이콘. DB에는 [key](소문자 문자열)로 저장한다. 키는 한 번 정하면 바꾸지 않는다(저장된 값과 어긋남).
 * 그림은 presentation 계층이 키에 맞는 Material Symbols 파일로 그린다.
 */
enum class CategoryIcon(val key: String) {
    RESTAURANT("restaurant"),
    CAFE("cafe"),
    BUS("bus"),
    TAXI("taxi"),
    GAS("gas"),
    HOME("home"),
    PHONE("phone"),
    BASKET("basket"),
    SHOPPING("shopping"),
    CLOTHES("clothes"),
    BEAUTY("beauty"),
    HOSPITAL("hospital"),
    FITNESS("fitness"),
    MOVIE("movie"),
    GAME("game"),
    MUSIC("music"),
    BOOK("book"),
    SCHOOL("school"),
    TRAVEL("travel"),
    BAR("bar"),
    GIFT("gift"),
    CELEBRATION("celebration"),
    HEART("heart"),
    PET("pet"),
    CHILD("child"),
    SHIELD("shield"),
    RECEIPT("receipt"),
    SALARY("salary"),
    WORK("work"),
    WALLET("wallet"),
    SAVINGS("savings"),
    MORE("more"),
    ;

    companion object {
        /** 저장된 키를 아이콘으로. 모르는 키(이후 버전에서 지운 아이콘 등)나 null이면 null. */
        fun fromKey(key: String?): CategoryIcon? = key?.let { k -> entries.firstOrNull { it.key == k } }
    }
}
