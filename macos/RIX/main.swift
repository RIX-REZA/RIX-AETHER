// RIX for macOS — a menu-bar front end for the bundled Aether core.
//
// The core is the same binary the other platforms use; it listens on a local
// SOCKS5 port, and this app points the system's SOCKS proxy at it. Full Tunnel
// is deliberately not offered here: hev-socks5-tunnel's macOS utun path needs
// a Network Extension or root at launch, and a half-working tunnel is worse
// than an honest proxy.
//
// No third-party dependencies: AppKit and Foundation only, so `swiftc` can
// build it on a stock runner without an Xcode project.

import AppKit
import Foundation
import Darwin

final class Controller: NSObject, NSApplicationDelegate, NSMenuDelegate {
    private var statusItem: NSStatusItem!
    private let menu = NSMenu()
    private var process: Process?
    private var connecting = false
    private var proxyOn = false

    private let socksPort = 1819
    private let httpPort = 1820

    // MARK: lifecycle

    func applicationDidFinishLaunching(_ notification: Notification) {
        statusItem = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
        if let button = statusItem.button {
            button.title = "RIX"
            button.image = NSImage(systemSymbolName: "shield.lefthalf.filled",
                                   accessibilityDescription: "RIX")
            button.imagePosition = .imageLeading
        }
        menu.delegate = self
        statusItem.menu = menu
        rebuildMenu()
    }

    func applicationWillTerminate(_ notification: Notification) {
        stopCore()
        if proxyOn { setSystemProxy(false) }
    }

    // MARK: menu

    func menuNeedsUpdate(_ menu: NSMenu) { rebuildMenu() }

    private func rebuildMenu() {
        menu.removeAllItems()

        let state = NSMenuItem(title: statusLine(), action: nil, keyEquivalent: "")
        state.isEnabled = false
        menu.addItem(state)
        menu.addItem(.separator())

        if process?.isRunning == true {
            menu.addItem(item("قطع اتصال / Disconnect", #selector(disconnect)))
        } else {
            let connect = item(connecting ? "در حال اتصال… / Connecting…" : "اتصال / Connect",
                               #selector(connect))
            connect.isEnabled = !connecting
            menu.addItem(connect)
        }

        menu.addItem(item(proxyOn ? "خاموش کردن پروکسی سیستم / System proxy off"
                                  : "روشن کردن پروکسی سیستم / System proxy on",
                          #selector(toggleProxy)))
        menu.addItem(.separator())
        menu.addItem(item("کپی آدرس SOCKS / Copy SOCKS address", #selector(copySocks)))
        menu.addItem(item("پوشهٔ گزارش‌ها / Open log folder", #selector(openLogs)))
        menu.addItem(.separator())
        menu.addItem(item("خروج / Quit", #selector(quit)))
    }

    private func item(_ title: String, _ action: Selector) -> NSMenuItem {
        let entry = NSMenuItem(title: title, action: action, keyEquivalent: "")
        entry.target = self
        return entry
    }

    private func statusLine() -> String {
        if process?.isRunning == true {
            return proxyOn ? "متصل · پروکسی روشن / Connected · proxy on"
                           : "متصل · پروکسی خاموش / Connected · proxy off"
        }
        if connecting { return "در حال اتصال / Connecting" }
        return "آماده / Ready"
    }

    // MARK: core

    private var coreURL: URL? {
        let bundled = Bundle.main.bundleURL
            .appendingPathComponent("Contents/Resources/core/aether")
        if FileManager.default.isExecutableFile(atPath: bundled.path) { return bundled }
        return nil
    }

    private var dataDir: URL {
        let base = FileManager.default.homeDirectoryForCurrentUser
            .appendingPathComponent("Library/Application Support/RIX", isDirectory: true)
        try? FileManager.default.createDirectory(at: base, withIntermediateDirectories: true)
        return base
    }

    @objc private func connect() {
        guard let core = coreURL else {
            alert("هستهٔ Aether در بستهٔ برنامه نیست / the Aether core is missing from the bundle")
            return
        }
        connecting = true
        rebuildMenu()

        let proc = Process()
        proc.executableURL = core
        proc.currentDirectoryURL = core.deletingLastPathComponent()
        proc.arguments = [
            "--socks", String(socksPort),
            "--http", String(httpPort),
            "--dns", "1.1.1.1,1.0.0.1",
            "--quick-reconnect",
            "--keepalive", "5",
        ]
        let log = dataDir.appendingPathComponent("core.log")
        FileManager.default.createFile(atPath: log.path, contents: nil)
        if let handle = try? FileHandle(forWritingTo: log) {
            proc.standardOutput = handle
            proc.standardError = handle
        }
        proc.terminationHandler = { [weak self] finished in
            DispatchQueue.main.async {
                self?.process = nil
                self?.connecting = false
                self?.rebuildMenu()
                if finished.terminationStatus != 0 {
                    self?.alert("هسته متوقف شد (کد \(finished.terminationStatus)) — گزارش را ببینید")
                }
            }
        }

        do {
            try proc.run()
            process = proc
            waitForPort(attempts: 60)
        } catch {
            connecting = false
            rebuildMenu()
            alert("اجرای هسته ناموفق بود: \(error.localizedDescription)")
        }
    }

    /// The core probes the edge before it listens, so the window is generous
    /// and the menu keeps saying "connecting" until the port answers.
    private func waitForPort(attempts: Int) {
        if attempts <= 0 {
            connecting = false
            rebuildMenu()
            alert("هسته در زمان مقرر پاسخ نداد / the core did not start listening in time")
            return
        }
        DispatchQueue.global().asyncAfter(deadline: .now() + 0.5) { [weak self] in
            guard let self else { return }
            if self.portIsOpen() {
                DispatchQueue.main.async {
                    self.connecting = false
                    self.rebuildMenu()
                    if !self.proxyOn { self.setSystemProxy(true) }
                }
            } else {
                self.waitForPort(attempts: attempts - 1)
            }
        }
    }

    private func portIsOpen() -> Bool {
        let socketFD = socket(AF_INET, SOCK_STREAM, 0)
        if socketFD < 0 { return false }
        defer { close(socketFD) }
        var address = sockaddr_in()
        address.sin_family = sa_family_t(AF_INET)
        address.sin_port = in_port_t(UInt16(socksPort).bigEndian)
        address.sin_addr.s_addr = inet_addr("127.0.0.1")
        let size = socklen_t(MemoryLayout<sockaddr_in>.size)
        let result = withUnsafePointer(to: &address) {
            $0.withMemoryRebound(to: sockaddr.self, capacity: 1) {
                Darwin.connect(socketFD, $0, size)
            }
        }
        return result == 0
    }

    @objc private func disconnect() {
        stopCore()
        if proxyOn { setSystemProxy(false) }
        rebuildMenu()
    }

    private func stopCore() {
        guard let proc = process else { return }
        proc.terminate()
        let deadline = Date().addingTimeInterval(5)
        while proc.isRunning && Date() < deadline { usleep(150_000) }
        if proc.isRunning { kill(proc.processIdentifier, SIGKILL) }
        process = nil
    }

    // MARK: system proxy

    @objc private func toggleProxy() {
        if !proxyOn && process?.isRunning != true {
            alert("اول وصل شوید / connect first")
            return
        }
        setSystemProxy(!proxyOn)
        rebuildMenu()
    }

    /// Sets or clears the SOCKS proxy on every enabled network service.
    ///
    /// `networksetup` needs administrator rights, so the command is run through
    /// `osascript`'s privileged path. One prompt covers every service, and the
    /// exact commands are what `networksetup -help` documents -- nothing here
    /// writes a plist behind the system's back.
    private func setSystemProxy(_ on: Bool) {
        let body = on
            ? """
              for svc in $(networksetup -listallnetworkservices | tail -n +2); do
                networksetup -setsocksfirewallproxy "$svc" 127.0.0.1 \(socksPort)
                networksetup -setsocksfirewallproxystate "$svc" on
              done
              """
            : """
              for svc in $(networksetup -listallnetworkservices | tail -n +2); do
                networksetup -setsocksfirewallproxystate "$svc" off
              done
              """
        let escaped = body
            .replacingOccurrences(of: "\\", with: "\\\\")
            .replacingOccurrences(of: "\"", with: "\\\"")
        let script = "do shell script \"\(escaped)\" with administrator privileges"
        let proc = Process()
        proc.executableURL = URL(fileURLWithPath: "/usr/bin/osascript")
        proc.arguments = ["-e", script]
        do {
            try proc.run()
            proc.waitUntilExit()
            proxyOn = on && proc.terminationStatus == 0
            if proc.terminationStatus != 0 {
                alert("تنظیم پروکسی سیستم انجام نشد / the system proxy could not be set")
            }
        } catch {
            alert("osascript: \(error.localizedDescription)")
        }
    }

    @objc private func copySocks() {
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString("socks5://127.0.0.1:\(socksPort)", forType: .string)
    }

    @objc private func openLogs() {
        NSWorkspace.shared.open(dataDir)
    }

    @objc private func quit() {
        NSApplication.shared.terminate(nil)
    }

    private func alert(_ text: String) {
        let alert = NSAlert()
        alert.messageText = "RIX"
        alert.informativeText = text
        alert.alertStyle = .warning
        alert.runModal()
    }
}

let app = NSApplication.shared
let controller = Controller()
app.delegate = controller
app.setActivationPolicy(.accessory)
app.run()
