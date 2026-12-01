// RIX for iOS — packet tunnel extension.
//
// Scaffold status, stated plainly: this extension configures a tunnel, starts
// the bundled Aether core and reports its state. What it does not yet do is
// hand the utun descriptor to the hev bridge — hev's iOS entry point wants a
// file descriptor, and wiring NEPacketTunnelProvider's flow into it is the one
// piece that still has to be finished. Until then the app is not published as
// an .ipa: iOS refuses an unsigned build, and shipping a tunnel that carries no
// packets would be worse than shipping nothing.
//
// Everything here is deliberately allocation-light. A tunnel extension gets a
// small memory budget (~15 MB on older devices) and is killed, not warned, when
// it exceeds it.

import NetworkExtension
import os.log

final class PacketTunnelProvider: NEPacketTunnelProvider {
    private let log = OSLog(subsystem: "com.rix.vpn.ios.tunnel", category: "tunnel")
    private var core: Process?

    override func startTunnel(options: [String: NSObject]?,
                              completionHandler: @escaping (Error?) -> Void) {
        guard let coreURL = Bundle.main.url(forResource: "aether", withExtension: nil) else {
            os_log("core missing from the extension bundle", log: log, type: .error)
            completionHandler(TunnelError.coreMissing)
            return
        }

        let settings = NEPacketTunnelNetworkSettings(tunnelRemoteAddress: "10.87.0.1")
        settings.mtu = 1400
        let ipv4 = NEIPv4Settings(addresses: ["10.87.0.2"], subnetMasks: ["255.255.255.0"])
        ipv4.includedRoutes = [NEIPv4Route.default()]
        settings.ipv4Settings = ipv4
        settings.dnsSettings = NEDNSSettings(servers: ["1.1.1.1", "1.0.0.1"])

        setTunnelNetworkSettings(settings) { [weak self] error in
            guard let self else { return }
            if let error {
                completionHandler(error)
                return
            }
            self.startCore(at: coreURL)
            os_log("tunnel settings applied; core started", log: self.log, type: .info)
            completionHandler(nil)
        }
    }

    override func stopTunnel(with reason: NEProviderStopReason,
                             completionHandler: @escaping () -> Void) {
        core?.terminate()
        core = nil
        completionHandler()
    }

    override func handleAppMessage(_ messageData: Data,
                                   completionHandler: ((Data?) -> Void)?) {
        // The app asks for a one-line state string. Anything richer belongs in
        // the app-facing log the container shares, not in an IPC round trip.
        let state = core?.isRunning == true ? "running" : "stopped"
        completionHandler?(Data(state.utf8))
    }

    private func startCore(at url: URL) {
        let process = Process()
        process.executableURL = url
        process.currentDirectoryURL = url.deletingLastPathComponent()
        process.arguments = [
            "--socks", "1819",
            "--http", "1820",
            "--dns", "1.1.1.1,1.0.0.1",
            "--quick-reconnect",
        ]
        do {
            try process.run()
            core = process
        } catch {
            os_log("core failed to start: %{public}@", log: log, type: .error,
                   error.localizedDescription)
        }
    }
}

enum TunnelError: LocalizedError {
    case coreMissing

    var errorDescription: String? {
        switch self {
        case .coreMissing:
            return "The Aether core is missing from the extension bundle."
        }
    }
}
