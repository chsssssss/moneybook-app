import Foundation
import Shared
import StoreKit

/// StoreKit 2 결제(ADR-0027). 상품은 `PurchaseConfig.UNLOCK_PRODUCT_ID` 하나이고 비소모성이다.
/// 판매를 켜기 전에는 Kotlin 쪽에서 부르지 않는다.
final class StoreKitPurchaseClient: StoreKitClient {
    private let productId = PurchaseConfig.shared.UNLOCK_PRODUCT_ID
    private var updates: Task<Void, Never>?

    /// StoreKit은 승인을 기다리는 결제(가족 승인 등)를 조회로 알려 주지 않아 앱이 켜져 있는 동안 기억한다. 메인 스레드에서만 쓴다.
    private var isWaitingForApproval = false

    func query(refresh: Bool, onResult: @escaping (PurchaseQuery) -> Void) {
        Task { @MainActor in
            var isSynced = true
            if refresh {
                do {
                    try await AppStore.sync()
                } catch {
                    // 로그인을 취소했거나 인터넷이 없다. 기기에 남은 구매가 있으면 그대로 연다.
                    isSynced = false
                }
            }
            if await isOwned() {
                isWaitingForApproval = false
                onResult(PurchaseQuery.owned)
            } else if isWaitingForApproval && !refresh {
                onResult(PurchaseQuery.pending)
            } else {
                // 거절되면 알림이 오지 않으므로 '구매 복원'을 누르면 대기 표시를 지운다.
                isWaitingForApproval = false
                onResult(isSynced ? PurchaseQuery.none : PurchaseQuery.unavailable)
            }
        }
    }

    func price(onResult: @escaping (String?) -> Void) {
        Task {
            onResult(await product()?.displayPrice)
        }
    }

    func purchase(onResult: @escaping (PurchaseAttempt) -> Void) {
        Task { @MainActor in
            guard let product = await product() else {
                onResult(PurchaseAttempt.failed)
                return
            }
            do {
                switch try await product.purchase() {
                case .success(.verified(let transaction)):
                    await transaction.finish()
                    isWaitingForApproval = false
                    onResult(PurchaseAttempt.completed)
                case .success(.unverified):
                    onResult(PurchaseAttempt.failed)
                case .pending:
                    isWaitingForApproval = true
                    onResult(PurchaseAttempt.pending)
                case .userCancelled:
                    onResult(PurchaseAttempt.cancelled)
                @unknown default:
                    onResult(PurchaseAttempt.failed)
                }
            } catch {
                onResult(PurchaseAttempt.failed)
            }
        }
    }

    func observeChanges(onChange: @escaping () -> Void) {
        updates?.cancel()
        updates = Task {
            for await result in StoreKit.Transaction.updates {
                if case .verified(let transaction) = result {
                    await transaction.finish()
                }
                onChange()
            }
        }
    }

    /// 환불된 구매는 `currentEntitlements`에 나오지 않는다.
    private func isOwned() async -> Bool {
        for await result in StoreKit.Transaction.currentEntitlements {
            if case .verified(let transaction) = result, transaction.productID == productId {
                return true
            }
        }
        return false
    }

    private func product() async -> StoreKit.Product? {
        try? await StoreKit.Product.products(for: [productId]).first
    }
}
