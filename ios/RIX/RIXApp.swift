// RIX for iOS — app target.
//
// The app is a thin shell: it owns a NETunnelProviderManager, which owns the
// packet-tunnel extension in ../PacketTunnel. Keeping the core and the bridge
// outside the app process is a requirement on iOS, not a preference: a tunnel
// must run in an extension, and an extension has a small, fixed memory budget.

import SwiftUI
import NetworkExtension

@main
struct RIXApp: App {
    @StateObject private var tunnel = TunnelController()
    var body: some Scene {
        WindowGroup {
            ContentView(tunnel: tunnel)
                .task { await tunnel.load() }
        }
    }
}

/// Owns the single NETunnelProviderManager and translates button presses into
/// start/stop calls. All of it is main-actor bound because the manager's
/// completion handlers arrive on an arbitrary queue.
@MainActor
final class TunnelController: ObservableObject {
    @Published var status: NEVPNStatus = .invalid
    @Published var message = "آماده / Ready"

    private var manager: NETunnelProviderManager?
    private var observer: NSObjectProtocol?

    func load() async {
        do {
            let managers = try await NETunnelProviderManager.loadAllFromPreferences()
            let manager = managers.first ?? NETunnelProviderManager()
            let proto = NETunnelProviderProtocol()
            proto.providerBundleIdentifier = "com.rix.vpn.ios.tunnel"
            proto.serverAddress = "RIX"
            manager.protocolConfiguration = proto
            manager.localizedDescription = "RIX"
            manager.isEnabled = true
            try await manager.saveToPreferences()
            try await manager.loadFromPreferences()

            self.manager = manager
            self.status = manager.connection.status
            observer = NotificationCenter.default.addObserver(
                forName: .NEVPNStatusDidChange,
                object: manager.connection,
                queue: .main
            ) { [weak self] _ in
                Task { @MainActor in
                    self?.status = manager.connection.status
                    self?.message = Self.describe(manager.connection.status)
                }
            }
            message = Self.describe(status)
        } catch {
            message = "تنظیم تونل ناموفق بود / tunnel setup failed: \(error.localizedDescription)"
        }
    }

    func connect() {
        guard let manager else { return }
        do {
            try manager.connection.startVPNTunnel()
        } catch {
            message = error.localizedDescription
        }
    }

    func disconnect() {
        manager?.connection.stopVPNTunnel()
    }

    private static func describe(_ status: NEVPNStatus) -> String {
        switch status {
        case .connected: return "متصل / Connected"
        case .connecting: return "در حال اتصال / Connecting"
        case .reasserting: return "بازسازی / Reasserting"
        case .disconnecting: return "در حال قطع / Disconnecting"
        case .disconnected: return "قطع / Disconnected"
        default: return "آماده / Ready"
        }
    }
}

struct ContentView: View {
    @ObservedObject var tunnel: TunnelController

    var body: some View {
        VStack(spacing: 24) {
            Spacer()
            Text("RIX")
                .font(.system(size: 44, weight: .bold, design: .rounded))
            Text(tunnel.message)
                .font(.callout)
                .foregroundStyle(.secondary)
            Spacer()
            Button(tunnel.status == .connected ? "قطع اتصال / Disconnect" : "اتصال / Connect") {
                if tunnel.status == .connected { tunnel.disconnect() } else { tunnel.connect() }
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .tint(Color(red: 0.33, green: 0.65, blue: 1.0))
            Spacer()
        }
        .padding(32)
        .background(
            LinearGradient(
                colors: [Color(red: 0.02, green: 0.03, blue: 0.06),
                         Color(red: 0.05, green: 0.08, blue: 0.14)],
                startPoint: .top, endPoint: .bottom
            ).ignoresSafeArea()
        )
        .preferredColorScheme(.dark)
    }
}
