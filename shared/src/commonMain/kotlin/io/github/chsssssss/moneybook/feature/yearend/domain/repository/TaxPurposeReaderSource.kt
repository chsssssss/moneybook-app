package io.github.chsssssss.moneybook.feature.yearend.domain.repository

import io.github.chsssssss.moneybook.feature.yearend.domain.service.TaxPurposeReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** 거래를 만드는 다른 feature가 연말정산 종류를 정할 때 쓴다. */
fun interface TaxPurposeReaderSource {
    /** @param excludeTransactionId 지난 선택을 찾을 때 보지 않을 거래(고치는 중인 거래). 없으면 null. */
    fun observe(excludeTransactionId: String?): Flow<TaxPurposeReader>

    companion object {
        /** 지난 기록과 카테고리 연결 없이 단어만 본다. */
        val WordsOnly = TaxPurposeReaderSource { flowOf(TaxPurposeReader.Empty) }
    }
}
