import SwiftUI
import Shared

@main
struct iOSApp: App {
    init() {
        IosKoinKt.doInitKoin(storeKit: StoreKitPurchaseClient())
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
