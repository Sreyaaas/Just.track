import SwiftUI
import UserNotifications

@main
struct JustTrackApp: App {
    @Environment(\.scenePhase) private var phase
    @StateObject private var prefs: Prefs
    @StateObject private var app: AppModel
    @StateObject private var lock: AppLock
    private let taps = NotificationTaps()
    private let coverWindow = CoverWindow()

    init() {
        let prefs = Prefs()
        #if DEBUG
        Demo.prepare(prefs)
        #endif
        _prefs = StateObject(wrappedValue: prefs)
        _app = StateObject(wrappedValue: AppModel(prefs: prefs))
        _lock = StateObject(wrappedValue: AppLock(enabled: prefs.appLock))
        UNUserNotificationCenter.current().delegate = taps
    }

    private var cover: CoverWindow.Kind {
        if lock.locked { return .locked }
        return phase != .active && (prefs.appLock || prefs.hideAmounts) ? .privacy : .none
    }

    var body: some Scene {
        WindowGroup {
            Themed {
                ZStack {
                    RootView()
                    if lock.locked { PrivacyCover() }
                }
            }
            .environmentObject(prefs)
            .environmentObject(app)
            .preferredColorScheme(Appearance(rawValue: prefs.appearance)?.scheme)
            .task {
                taps.open = { app.open($0) }
                await app.start()
                #if DEBUG
                await Demo.run(app)
                #endif
            }
            .onOpenURL { app.open($0) }
            .onChange(of: cover, initial: true) { _, kind in
                coverWindow.show(kind, lock: lock, prefs: prefs)
            }
            .onChange(of: phase, initial: true) { _, new in
                if new == .background && prefs.appLock { lock.lock() }
                if new == .active {
                    Task {
                        await lock.unlock()
                        await app.becameActive()
                    }
                }
            }
        }
    }
}
