package io.github.chsssssss.moneybook.core.util

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** 새 엔티티 ID(UUID 문자열)를 만든다. 테스트에서 고정 ID를 쓰도록 주입한다. */
fun interface IdGenerator {
    fun newId(): String
}

/** 무작위 UUID v4 문자열. 예) "0f8fad5b-d9cb-469f-a165-70867728950e" */
class UuidIdGenerator : IdGenerator {
    @OptIn(ExperimentalUuidApi::class)
    override fun newId(): String = Uuid.random().toString()
}
