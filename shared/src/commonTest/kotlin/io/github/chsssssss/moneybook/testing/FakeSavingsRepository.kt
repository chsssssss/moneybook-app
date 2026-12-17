package io.github.chsssssss.moneybook.testing

import io.github.chsssssss.moneybook.feature.savings.domain.model.SavingsProduct
import io.github.chsssssss.moneybook.feature.savings.domain.repository.SavingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** 메모리 저장소. DB와 같게 계좌당 하나만 허용한다. */
class FakeSavingsRepository : SavingsRepository {
    val products = MutableStateFlow<Map<String, SavingsProduct>>(emptyMap())

    override fun observeAll(): Flow<List<SavingsProduct>> =
        products.map { map -> map.values.sortedWith(compareBy({ it.terms.maturityDate }, { it.createdAt })) }
    override suspend fun findById(id: String): SavingsProduct? = products.value[id]
    override suspend fun findByAccountId(accountId: String): SavingsProduct? =
        products.value.values.firstOrNull { it.accountId == accountId }
    override suspend fun insert(product: SavingsProduct) {
        check(product.id !in products.value && findByAccountId(product.accountId) == null) { "duplicate ${product.id}" }
        products.value += product.id to product
    }
    override suspend fun update(product: SavingsProduct) {
        check(product.id in products.value)
        products.value += product.id to product
    }
}
