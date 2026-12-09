import LocalAuthentication
import SwiftUI

/// Face ID, Touch ID or the passcode before the app shows anything.
@MainActor
final class AppLock: ObservableObject {
    @Published private(set) var locked: Bool
    @Published private(set) var message: String?
    private var asking = false

    init(enabled: Bool) { locked = enabled }

    func lock() {
        locked = true
        message = nil
    }

    func unlock() async {
        guard locked, !asking else { return }
        asking = true
        defer { asking = false }
        if await Self.confirm("Unlock just.track", unavailable: { self.message = $0 }) {
            locked = false
            message = nil
        }
    }

    static func confirm(_ reason: String, unavailable: (String) -> Void = { _ in }) async -> Bool {
        let context = LAContext()
        var error: NSError?
        guard context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) else {
            unavailable("Set a passcode on this iPhone to use app lock.")
            return false
        }
        return (try? await context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason)) ?? false
    }
}

struct LockScreen: View {
    @ObservedObject var lock: AppLock
    @Environment(\.palette) private var palette

    var body: some View {
        VStack(spacing: 20) {
            Image(systemName: "lock.fill").font(.largeTitle).foregroundStyle(palette.primary)
            Text("just.track is locked").font(.title3.weight(.semibold))
            if let message = lock.message {
                Text(message).font(.footnote).foregroundStyle(.secondary).multilineTextAlignment(.center)
            }
            Button("Unlock") { Task { await lock.unlock() } }.buttonStyle(.borderedProminent)
        }
        .padding(32)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(palette.background)
    }
}

/// Hides amounts in the app switcher.
struct PrivacyCover: View {
    @Environment(\.palette) private var palette

    var body: some View {
        palette.background
            .overlay { Image(systemName: "eye.slash.fill").font(.largeTitle).foregroundStyle(.secondary) }
            .ignoresSafeArea()
    }
}

/// A window above everything else, so the lock also covers open sheets and alerts.
@MainActor
final class CoverWindow {
    enum Kind { case none, privacy, locked }

    private var window: UIWindow?

    func show(_ kind: Kind, lock: AppLock, prefs: Prefs) {
        guard kind != .none else {
            window?.isHidden = true
            window = nil
            return
        }
        guard let scene = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }).first else { return }
        let cover = window ?? UIWindow(windowScene: scene)
        cover.windowLevel = .alert + 1
        cover.overrideUserInterfaceStyle = switch Appearance(rawValue: prefs.appearance) {
        case .light: .light
        case .dark: .dark
        default: .unspecified
        }
        cover.rootViewController = UIHostingController(
            rootView: Themed {
                if kind == .locked { LockScreen(lock: lock) } else { PrivacyCover() }
            }
            .environmentObject(prefs)
        )
        cover.isHidden = false
        window = cover
    }
}
