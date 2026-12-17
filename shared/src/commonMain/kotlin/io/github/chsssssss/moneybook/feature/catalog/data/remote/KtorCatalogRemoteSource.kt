package io.github.chsssssss.moneybook.feature.catalog.data.remote

import io.github.chsssssss.moneybook.feature.catalog.domain.repository.CatalogRemoteSource
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException

/** 배포된 카탈로그를 GET으로 받는다. 요청에 사용자 정보를 넣지 않는다. */
class KtorCatalogRemoteSource(
    private val client: HttpClient,
    private val baseUrl: String = CatalogConfig.BASE_URL,
) : CatalogRemoteSource {
    override val isConfigured: Boolean get() = baseUrl.isNotBlank()

    override suspend fun fetchManifest(): Result<String> = fetch("manifest.json").map { it.decodeToString() }

    override suspend fun fetchFile(path: String): Result<ByteArray> = fetch(path.trimStart('/'))

    private suspend fun fetch(path: String): Result<ByteArray> = try {
        val response: HttpResponse = client.get("${baseUrl.trimEnd('/')}/$path")
        if (response.status.isSuccess()) {
            Result.success(response.bodyAsBytes())
        } else {
            Result.failure(IllegalStateException("HTTP ${response.status.value}"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
