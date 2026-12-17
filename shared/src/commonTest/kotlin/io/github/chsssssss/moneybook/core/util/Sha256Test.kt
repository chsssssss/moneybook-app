package io.github.chsssssss.moneybook.core.util

import kotlin.test.Test
import kotlin.test.assertEquals

/** NIST FIPS 180-4 예제와 패딩 경계(55·56·64바이트), 한글 UTF-8. */
class Sha256Test {
    private fun hex(text: String) = Sha256.hex(text.encodeToByteArray())

    @Test
    fun nistVectors() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", hex(""))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex("abc"))
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            hex("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq"),
        )
        assertEquals("cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0", hex("a".repeat(1_000_000)))
    }

    @Test
    fun paddingBoundaries() {
        assertEquals("d5e285683cd4efc02d021a5c62014694958901005d6f71e89e0989fac77e4072", hex("x".repeat(55)))
        assertEquals("04c26261370ee7541549d16dee320c723e3fd14671e66a099afe0a377c16888e", hex("x".repeat(56)))
        assertEquals("7ce100971f64e7001e8fe5a51973ecdfe1ced42befe7ee8d5fd6219506b5393c", hex("x".repeat(64)))
    }

    @Test
    fun koreanUtf8() {
        assertEquals("fd2ecbaed280b85f94c417a04ac13834f4416ea7eda3f087e662d2ab71ede24a", hex("가계부"))
    }
}
