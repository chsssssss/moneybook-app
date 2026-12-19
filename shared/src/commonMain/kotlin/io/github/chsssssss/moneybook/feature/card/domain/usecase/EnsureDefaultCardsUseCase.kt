package io.github.chsssssss.moneybook.feature.card.domain.usecase

import io.github.chsssssss.moneybook.core.model.Account
import io.github.chsssssss.moneybook.core.model.AccountType
import io.github.chsssssss.moneybook.core.model.CardKind
import io.github.chsssssss.moneybook.core.util.TransactionRunner
import io.github.chsssssss.moneybook.feature.asset.domain.repository.AccountRepository
import io.github.chsssssss.moneybook.feature.card.domain.model.DefaultCardItem
import io.github.chsssssss.moneybook.feature.card.domain.model.DefaultCardNames
import io.github.chsssssss.moneybook.feature.card.domain.model.UserCard
import io.github.chsssssss.moneybook.feature.card.domain.repository.CardRepository
import kotlin.time.Clock

/**
 * 계좌와 카드가 하나도 없을 때(처음 설치)만 기본 통장 1개, 체크카드 1장, 신용카드 1장을 한 트랜잭션으로 넣는다.
 *
 * - 통장: 입출금(BANK), 초기 잔액 0원. 체크카드는 연결 계좌가 필수라 함께 만든다.
 * - 체크카드: 통장에 연결. 신용카드: 대금 출금 계좌 = 통장, 이용기간·결제일·실적 정책 없음(추측하지 않는다).
 * - 계좌나 카드가 하나라도 있으면(비활성 포함) 아무것도 하지 않는다. 여러 번 실행해도 결과가 같다(멱등).
 *
 * @return 기본 통장·카드를 넣었으면 true
 */
class EnsureDefaultCardsUseCase(
    private val accounts: AccountRepository,
    private val cards: CardRepository,
    private val names: DefaultCardNames,
    private val runner: TransactionRunner,
    private val clock: Clock,
) {
    suspend operator fun invoke(): Boolean {
        // 이름은 트랜잭션 밖에서 먼저 읽는다(리소스 읽기가 DB 트랜잭션을 오래 잡지 않게).
        val bankName = names.nameOf(DefaultCardItem.BANK_ACCOUNT)
        val checkName = names.nameOf(DefaultCardItem.CHECK_CARD)
        val creditName = names.nameOf(DefaultCardItem.CREDIT_CARD)
        return runner.inTransaction {
            if (accounts.getAccounts().isNotEmpty() || cards.getCards().isNotEmpty()) return@inTransaction false
            val now = clock.now()
            val bankId = DefaultCardItem.BANK_ACCOUNT.id
            accounts.insert(
                Account(
                    id = bankId,
                    name = bankName,
                    type = AccountType.BANK,
                    initialBalance = 0L,
                    isActive = true,
                    sortOrder = 0,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            listOf(
                Triple(DefaultCardItem.CHECK_CARD, checkName, CardKind.CHECK),
                Triple(DefaultCardItem.CREDIT_CARD, creditName, CardKind.CREDIT),
            ).forEachIndexed { index, (item, name, kind) ->
                cards.insert(
                    UserCard(
                        id = item.id,
                        name = name,
                        kind = kind,
                        linkedAccountId = bankId,
                        billingCycle = null,
                        catalogCardId = null,
                        isActive = true,
                        sortOrder = index,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            true
        }
    }
}
