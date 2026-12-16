import SwiftUI
import Shared

@main
struct iOSApp: App {
    init() {
        IosKoinKt.doInitKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}
