package io.github.chsssssss.moneybook.feature.catalog.domain.service

import io.github.chsssssss.moneybook.core.util.Sha256
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CardCatalog
import io.github.chsssssss.moneybook.feature.catalog.domain.model.CatalogManifest
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogDecoder
import io.github.chsssssss.moneybook.feature.catalog.domain.repository.DecodeResult

/** manifest를 보고 내린 판단. */
sealed interface CatalogDecision {
    /** 같은 버전이라 다시 받지 않는다(명세 7.7). */
    data object UpToDate : CatalogDecision

    /** 새 버전. [CatalogManifest.cardsPath]를 받아 [CatalogVerifier.verifyCards]로 확인한다. */
    data class Download(val manifest: CatalogManifest) : CatalogDecision

    data class Rejected(val error: CatalogError) : CatalogDecision
}

/** 받은 cards 파일의 확인 결과. [Valid]일 때만 DB에 반영한다. */
sealed interface CatalogVerification {
    data class Valid(val catalog: CardCatalog) : CatalogVerification
    data class Invalid(val errors: List<CatalogError>) : CatalogVerification
}

/**
 * 카탈로그 업데이트의 확인 단계(명세 7.6): manifest 판단 → 해시 → 해석 → 버전·내용 검증.
 * 네트워크·DB 없이 문자열과 바이트만 다룬다. 실패하면 기존 데이터는 그대로 두는 것이 호출자의 책임이다.
 *
 * @param appVersion 지금 앱 버전 코드(manifest의 minAppVersion과 비교, C13)
 */
class CatalogVerifier(
    private val decoder: CatalogDecoder,
    private val appVersion: Int,
    private val supportedSchemaVersion: Int = CatalogValidator.SUPPORTED_SCHEMA_VERSION,
) {
    /**
     * @param currentCatalogVersion 지금 가진 catalogVersion(내장 JSON도 버전이 있다). 아무것도 없으면 null.
     */
    fun decide(manifestText: String, currentCatalogVersion: Int?): CatalogDecision {
        val schema = decoder.schemaVersion(manifestText)
        if (schema != supportedSchemaVersion) return CatalogDecision.Rejected(CatalogError.UnsupportedSchema(schema))
        val manifest = when (val result = decoder.manifest(manifestText)) {
            is DecodeResult.Success -> result.value
            is DecodeResult.Failure -> return CatalogDecision.Rejected(CatalogError.Malformed(result.message))
        }
        manifest.minAppVersion?.let { if (appVersion < it) return CatalogDecision.Rejected(CatalogError.AppTooOld(it)) }
        return when {
            currentCatalogVersion == null || manifest.catalogVersion > currentCatalogVersion -> CatalogDecision.Download(manifest)
            manifest.catalogVersion == currentCatalogVersion -> CatalogDecision.UpToDate
            else -> CatalogDecision.Rejected(CatalogError.Downgrade(currentCatalogVersion, manifest.catalogVersion))
        }
    }

    /** 받은 cards 파일을 manifest와 대조한다. [storedRevisions]는 DB에 있는 상품별 최신 revision. */
    fun verifyCards(manifest: CatalogManifest, bytes: ByteArray, storedRevisions: Map<String, Int>): CatalogVerification {
        if (!Sha256.hex(bytes).equals(manifest.cardsSha256.trim(), ignoreCase = true)) {
            return CatalogVerification.Invalid(listOf(CatalogError.HashMismatch))
        }
        val catalog = when (val parsed = parse(bytes.decodeToString())) {
            is CatalogVerification.Valid -> parsed.catalog
            is CatalogVerification.Invalid -> return parsed
        }
        if (!CatalogValidator.matches(manifest, catalog)) return CatalogVerification.Invalid(listOf(CatalogError.ManifestMismatch))
        return checked(catalog, storedRevisions)
    }

    /**
     * 앱에 들어 있는 cards 파일(최초 실행). 해시를 대조할 manifest가 없으므로 해석과 내용 검증만 한다.
     */
    fun verifyBundled(text: String, storedRevisions: Map<String, Int> = emptyMap()): CatalogVerification =
        when (val parsed = parse(text)) {
            is CatalogVerification.Valid -> checked(parsed.catalog, storedRevisions)
            is CatalogVerification.Invalid -> parsed
        }

    private fun parse(text: String): CatalogVerification {
        val schema = decoder.schemaVersion(text)
        if (schema != supportedSchemaVersion) return CatalogVerification.Invalid(listOf(CatalogError.UnsupportedSchema(schema)))
        return when (val result = decoder.catalog(text)) {
            is DecodeResult.Success -> CatalogVerification.Valid(result.value)
            is DecodeResult.Failure -> CatalogVerification.Invalid(listOf(CatalogError.Malformed(result.message)))
        }
    }

    private fun checked(catalog: CardCatalog, storedRevisions: Map<String, Int>): CatalogVerification {
        val errors = CatalogValidator.validate(catalog, storedRevisions, supportedSchemaVersion)
        return if (errors.isEmpty()) CatalogVerification.Valid(catalog) else CatalogVerification.Invalid(errors)
    }
}
