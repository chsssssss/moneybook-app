package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextResult
import io.github.chsssssss.moneybook.feature.ledger.domain.repository.CaptureTextSource
import kotlinx.coroutines.CompletableDeferred

/** [result]를 돌려준다. [gate]를 넣으면 완료될 때까지 읽는 중으로 남는다. */
class FakeCaptureTextSource(
    var result: CaptureTextResult = CaptureTextResult.Cancelled,
    var gate: CompletableDeferred<Unit>? = null,
) : CaptureTextSource {
    var calls = 0

    override suspend fun pick(): CaptureTextResult {
        calls++
        gate?.await()
        return result
    }
}
