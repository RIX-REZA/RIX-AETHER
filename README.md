<div align="center">
  <img src="docs/banner.svg" alt="RIX — WARP and MASQUE network client" width="920">
  <h1>RIX-AETHER</h1>
  <h3>NETWORK CONTROL // ANDROID · WINDOWS · MACOS</h3>
  <p><strong>A connection is only real when traffic makes it through.</strong></p>
  <p>Developed and maintained by <a href="https://github.com/rix-reza">REZA-RIX</a></p>

  <p>
    <a href="https://github.com/RIX-REZA/aether-private/releases/latest"><img src="https://img.shields.io/github/v/release/RIX-REZA/aether-private?style=for-the-badge&color=53A6FF&label=LATEST%20RELEASE" alt="Latest release"></a>
    <a href="https://github.com/RIX-REZA/aether-private/releases"><img src="https://img.shields.io/github/downloads/RIX-REZA/aether-private/total?style=for-the-badge&color=7AD8FF&label=DOWNLOADS" alt="Downloads"></a>
    <a href="https://github.com/RIX-REZA/aether-private/actions/workflows/release.yml"><img src="https://img.shields.io/github/actions/workflow/status/RIX-REZA/aether-private/release.yml?branch=main&style=for-the-badge&label=RELEASE%20CI" alt="Release CI"></a>
  </p>
  <p>
    <a href="README.md"><strong>ENGLISH</strong></a> · <a href="README.fa.md">فارسی</a> · <a href="https://github.com/RIX-REZA/aether-private/releases/latest">DOWNLOAD</a> · <a href="https://github.com/rix-reza">DEVELOPER</a>
  </p>
</div>

---

<table>
  <tr>
    <td align="center" width="33%">
      <h3>🎯 MISSION</h3>
      <strong>Verified connectivity</strong><br>
      No fake green state. RIX verifies a real request through the tunnel.
    </td>
    <td align="center" width="33%">
      <h3>🧩 LOADOUT</h3>
      <strong>6 transport options</strong><br>
      MASQUE, HTTP/2, WireGuard and layered modes.
    </td>
    <td align="center" width="33%">
      <h3>🖥️ PLATFORMS</h3>
      <strong>Android · Windows · macOS</strong><br>
      Mobile VPN, a desktop tunnel and a menu-bar client.
    </td>
  </tr>
</table>

## 🖼️ INTERFACE

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/home-screen.svg" alt="RIX for Android home screen: hamburger menu, connect orb, session clock and the optional-scan tip" width="250"><br>
      <sub><strong>Android · home</strong> — hamburger drawer, the connect orb, the one-time optional-scan tip and the three live tiles.</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/android-scanner.svg" alt="RIX for Android edge scanner: live 128 of 200 progress and a ranked list of addresses that answered" width="250"><br>
      <sub><strong>Android · edge scanner</strong> — every candidate probed with real TCP + TLS/SNI, with live progress and a ranked list.</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/windows-home.svg" alt="RIX for Windows home window: title bar with Telegram and GitHub icons, the connect dial and the exit IP" width="440"><br>
      <sub><strong>Windows · home</strong> — icon-only Telegram and GitHub in the title bar, the connect dial, the exit IP and a one-line scan heartbeat.</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/windows-scanner.svg" alt="RIX for Windows edge scanner: ranked address chips, the core-to-exit stage strip and the probe controls" width="440"><br>
      <sub><strong>Windows · edge scanner</strong> — 128 / 200 progress, ranked address chips and the core → listener → tunnel → exit stage strip.</sub>
    </td>
  </tr>
</table>

## 🕹️ COMMAND CENTER

| 01 · START | 02 · EXPLORE | 03 · UNDER THE HOOD | 04 · SUPPORT |
|:---:|:---:|:---:|:---:|
| [Downloads](#-deployment-zone) | [Features](#-feature-unlocks) | [Architecture](#-network-map) | [Troubleshooting](#-mission-support) |
| [Quick facts](#-system-profile) | [Transports](#-transport-loadout) | [Build](#-build-lab) | [Privacy](#-privacy--permissions) |

## ⚡ DEPLOYMENT ZONE

<div align="center">
  <a href="https://github.com/RIX-REZA/aether-private/releases/latest"><img src="https://img.shields.io/badge/GET_THE_LATEST_BUILD-OPEN_RELEASES-53A6FF?style=for-the-badge&logo=github&logoColor=white" alt="Get the latest build"></a>
</div>

| Package | Latest published artifact | Notes |
|:--|:--|:--|
| **Android · ARMv7** | [`RIX-AETHER-Android-ARMv7.apk`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Android-ARMv7.apk) | 32-bit ARM devices, `armeabi-v7a` |
| **Android · ARM64** | [`RIX-AETHER-Android-ARM64.apk`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Android-ARM64.apk) | 64-bit ARM devices, `arm64-v8a` |
| **Android · x86_64** | [`RIX-AETHER-Android-x86_64.apk`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Android-x86_64.apk) | Emulators and ChromeOS, `x86_64` |
| **Android · Universal** | [`RIX-AETHER-Android-Universal.apk`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Android-Universal.apk) | Both ARM ABIs; use this if unsure |
| **Windows x64** | [`Portable`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Windows-x64-Portable.zip) · [`Setup`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Windows-x64-Desktop-Setup.exe) | Most desktops; Full Tunnel included |
| **Windows x86** | [`Portable`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Windows-x86-Portable.zip) · [`Setup`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Windows-x86-Desktop-Setup.exe) | 32-bit Windows 10 |
| **Windows ARM64** | [`Portable`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Windows-ARM64-Portable.zip) · [`Setup`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-Windows-ARM64-Desktop-Setup.exe) | Windows on ARM |
| **macOS · Apple silicon** | [`RIX-AETHER-macOS-ARM64.zip`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-macOS-ARM64.zip) | Menu-bar client, macOS 11+ |
| **macOS · Intel** | [`RIX-AETHER-macOS-x64.zip`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/RIX-AETHER-macOS-x64.zip) | Menu-bar client, macOS 11+ |
| **Checksums** | [`SHA256SUMS.txt`](https://github.com/RIX-REZA/aether-private/releases/download/v1.0.10/SHA256SUMS.txt) | One manifest plus a `.sha256` beside every file; no standalone core is published here |
| **Release Notes** | [v1.0.10](https://github.com/RIX-REZA/aether-private/releases/tag/v1.0.10) | What changed in 1.0.10 |

> **Upgrading from 1.0.8:** a v3 signing lineage lets 1.0.10 install over the
> old build without uninstalling. The disclosed key signs API 24–32 and a new,
> secret-held key signs API 33+ with proof of rotation. See [SECURITY.md](SECURITY.md).

<details>
  <summary><strong>📦 Release integrity · SHA-256</strong></summary>

  ```text
  sha256sum -c SHA256SUMS.txt
  ```

  `SHA256SUMS.txt` is generated from the files actually uploaded to the release,
  so it is the authoritative list. Each artifact also has a `<filename>.sha256`
  sidecar, which is what the in-app core updater downloads.

</details>

### 🧾 Is this build official?

Download from the [releases page](https://github.com/RIX-REZA/aether-private/releases) and nowhere else. Anything from another source is somebody else's build, however it is signed. Two checks are available for the current multi-platform artifacts:

1. **Checksum.** `SHA256SUMS.txt` covers every published file, and every artifact also has a `<filename>.sha256` sidecar. Compare the file you downloaded (`sha256sum -c SHA256SUMS.txt`). This catches a truncated or swapped download and nothing more — anyone can publish a matching sum for their own file.
2. **Android signature.** `apksigner verify --print-certs RIX-AETHER-Android-Universal.apk` prints the certificate the build was signed with. It proves the file was not signed by some *other* key. It does **not** prove the build is ours: a signing key can be copied along with a build, so a forged APK can show the same fingerprint. [SECURITY.md](SECURITY.md) is the full account of the key history and the rotation plan.

All artifacts are built by the single workflow `.github/workflows/release.yml` in this repository: Android native libraries and signed APKs on Linux, Windows executables and installers on Windows runners (x64, x86 and ARM64), and the macOS bundle on a macOS runner. The workflow publishes a release only from its own run; no file is copied from another repository or downloaded pre-built. These files do **not** carry GitHub build attestations, so `gh attestation verify` is not available for this set.

If you redistribute a modified build, [TRADEMARK.md](TRADEMARK.md) lists what has to change first — the name, the application id and the icons. Forking is allowed and this project does not try to prevent it; the name and the artwork are what stay here.

> [!NOTE]
> Version **1.0.10** is the first release with a working Windows Full Tunnel: an unelevated UI starts `RIX-Tunnel.exe` through `runas`, and the helper — not the UI — owns Wintun, the interface-scoped default route and the kill switch. All five scan engines now work, because the connect budget follows the mode instead of a single 15-second window (Turbo 20 s → Ironclad 180 s on Android, 60 s → 300 s on Windows). MASQUE and WireGuard get a per-operator profile (`CarrierProfile`), with MCI, Irancell, Rightel, Shatel and Asiatech tuned individually and the scanned WARP edge injected as `--peer` on retries. Both platforms move to the “aurora” palette, every Psiphon country is selectable, and the app can update its own core from the release it was installed from.
>
> Version **1.0.10** also ships every architecture: Android ARMv7, ARM64, x86_64 and Universal; Windows x64, x86 and ARM64 (portable and installer each); and macOS on Apple silicon and Intel, built for the first time.
>
> Version **1.0.8** fixed the Windows scanner card that could stay on "scanning" after the scan had finished, and made the Android scanner real with TCP + TLS/SNI probes and a ranked list.
>
> [!IMPORTANT]
> Users upgrading from **1.0.2 or older** must uninstall the old build once because those versions used a changing CI debug signature. Builds from **1.0.3 onward** use the fixed signing identity documented in the repository.
>
> The macOS bundle is ad-hoc signed and not notarised; the first launch shows the standard "unidentified developer" prompt. iOS builds from this repository only when Apple signing secrets are configured — see the release notes.

## 🏆 FEATURE UNLOCKS

<table>
  <tr>
    <td width="50%">
      <h3>🟢 REAL CONNECTION CHECK</h3>
      RIX does not mark a session as connected just because a socket opened. It waits for a real request to travel through the tunnel and return.
    </td>
    <td width="50%">
      <h3>🔁 SMART FALLBACK</h3>
      When a transport cannot prove connectivity, RIX can try a ranked fallback chain and remember the transport that worked.
    </td>
  </tr>
  <tr>
    <td>
      <h3>🧭 SPLIT TUNNEL</h3>
      Route all apps, selected apps, or all apps except the ones you choose. The RIX app is excluded from its own tunnel to avoid routing loops.
    </td>
    <td>
      <h3>📊 LIVE TELEMETRY</h3>
      View upload/download counters, packet counts, session duration and the verified egress details.
    </td>
  </tr>
  <tr>
    <td>
      <h3>🎛️ QUICK PRESETS</h3>
      Switch between five presets for default, resilient, speed, DPI-resistance and low-power use.
    </td>
    <td>
      <h3>🧰 DEEP CONTROL</h3>
      Common core settings are exposed as controls; advanced options remain available through the custom-arguments field.
    </td>
  </tr>
</table>

- 🌗 Dark, light and follow-system appearance.
- 🧾 Live, colour-coded logs that can be copied or cleared.
- 🌐 IPv4 and IPv6 tunnel routes.
- 🧪 Visible connection stages: idle, preparing, connecting, verifying, running and error.
- 🪜 A stage strip lights each hop on evidence — core, listener, Psiphon, tunnel, exit — so a listener that merely opened a port is never drawn as a tunnel.
- 🛑 A second tap on the connect button cancels an attempt that is still in flight.
- 🔒 No account, analytics SDK, ads, telemetry or crash-reporting service is built into the app, as documented by the project.
- 🧱 **Five scan engines**, each with a connect budget that matches what it does: Turbo, Balanced, Thorough, Verified and Ironclad.
- 🛡️ **Windows Full Tunnel (x64)** with an interface-scoped default route, bypass routes for the WARP endpoints and a fail-closed kill switch.
- 📡 **Carrier profiles** for MCI, Irancell, Rightel, Shatel and Asiatech, with a switch to turn the tuning off.
- 🔄 **In-app updates**: the app checks this repository for a newer build, and can download and verify a newer core.
- 🌍 **Every Psiphon country**, searchable, on Android and Windows. No beta label.

## 🧩 TRANSPORT LOADOUT

| Transport | Underlying mode | What it is useful for |
|:--|:--|:--|
| **MASQUE / HTTP-3** | QUIC / UDP | Low-latency path when UDP is available |
| **MASQUE / HTTP-2** | TLS / TCP 443 | TCP fallback when UDP is blocked |
| **WireGuard** | WireGuard | Lightweight transport where it is reachable |
| **Gool** | WireGuard inside MASQUE | Layered transport option |
| **Gool Classic** | WireGuard inside WireGuard | Alternative encapsulation mode |
| **MASQUE-in-MASQUE** | Nested MASQUE | Additional encapsulation at the cost of extra overhead |

### 🎚️ QUICK PRESET SELECTOR

| Preset | Configuration profile |
|:--|:--|
| **Default** | Core defaults with MASQUE / HTTP-3 |
| **Iran · Resilient** | MASQUE / HTTP-2 over TCP 443, fragmentation, thorough scan and fallback |
| **Fastest** | MASQUE / HTTP-3 with turbo scan and high-performance profile |
| **Anti-DPI** | MASQUE-in-MASQUE with thorough scan and fragmentation |
| **Low Power** | WireGuard with low-power profile and longer keepalive |

## 🗺️ NETWORK MAP

<div align="center">
  <img src="docs/architecture.svg" alt="RIX network architecture: Android apps, TUN, tun2socks, local SOCKS5, Aether core and WARP/MASQUE" width="1000">
</div>

### Full-device tunnel

```text
ANDROID APPS
     │
     ▼
VpnService / TUN
     │
     ▼
hev tun2socks bridge
     │
     ▼
SOCKS5 · 127.0.0.1:1819
     │
     ▼
Aether Rust core · libaether.so
     │
     ▼
WARP / MASQUE ─────────► INTERNET
```

### Connection sequence

```text
IDLE → PREPARING → CONNECTING → VERIFYING → RUNNING
                         │
                         └──────────────→ ERROR
```

1. RIX creates the TUN interface and applies addresses, DNS, routes and split-tunnel rules.
2. It selects a transport candidate: your choice, the last known-good transport, then the resilience ranking.
3. The core must open its SOCKS5 endpoint before the packet bridge is started.
4. The packet engine is started and checked.
5. A real request is sent through the local SOCKS5 path. If it does not return within the attempt budget, the next eligible candidate is tried.
6. The session clock starts only after the tunnel is verified.

<details>
  <summary><strong>⏱️ Connection budgets</strong></summary>

  | Stage | Budget |
  |:--|--:|
  | Core opens SOCKS5 · Turbo / Balanced / Thorough / Verified / Ironclad | 20 / 35 / 70 / 90 / 180 s |
  | First candidate is verified | max(mode probe budget, 20 s) |
  | Each fallback candidate | max(mode probe budget, 10 s) |
  | Psiphon last hop | 60 s |
  | Single probe | 6 s |
  | Candidates per attempt | 3 |

  The core probes the edge *before* it opens its SOCKS5 listener, so the mode
  decides how long that takes. A single fixed window — 15 seconds in 1.0.8 —
  let Turbo through and declared every slower engine dead while it was still
  working.
</details>

## 🎮 TWO OPERATING MODES

| Mode | Traffic capture | Use case |
|:--|:--|:--|
| **Full-device VPN** | Apps routed through Android `VpnService` | Normal device-wide VPN usage |
| **SOCKS5 Proxy** | No TUN capture | Use when another VPN owns the device or only one app needs the proxy |

## 🖥️ WINDOWS · DESKTOP STAGE

The Windows client uses the same core and transport logic, with a desktop interface.

| Item | Details |
|:--|:--|
| Interface | Borderless window drawn by an embedded WebView2 page, with rounded corners where the system provides them; the same stage strip, chart and readings as the phone |
| Languages and skins | Persian and English, light and dark, in the 1.0.10 aurora palette |
| Architectures | x64, x86 and ARM64 — app, tunnel helper, core, portable ZIP and installer for each |
| Installer | Per-user setup; no driver and no administrator prompt for the normal install path |
| Portable | Extract the ZIP and run `RIX.exe`; with `portable.marker` present, settings and data stay in `data\` beside the executable |
| Minimum OS | Windows 10 version 1809 (build 17763) or newer |
| WebView2 | The installer and portable archive include Microsoft's bootstrapper for machines that do not have it |
| Psiphon | Last-hop egress chain, all 249 countries, searchable |
| Full Tunnel | **x64 only** — Wintun through the elevated helper; interface-scoped default route, bypass routes and a fail-closed kill switch |

> [!WARNING]
> **Proxy mode** configures the per-user Windows system proxy (WinINET); it is not a full-device tunnel, so Edge, Chrome, Office and other applications that respect the proxy can use it while Firefox and apps that open their own sockets may bypass it. **Full Tunnel** covers the whole device, but needs the one administrator prompt that starts `RIX-Tunnel.exe`. The tunnel helper is x64 only in this release: hev publishes a win64 build, so the x86 and ARM64 packages run in proxy mode and the UI reports Full Tunnel as unavailable rather than opening a mode that cannot work.

The Full Tunnel helper is the only component that runs elevated. It finds the physical adapter with `GetBestInterface` before the tunnel exists, adds the default route on the tunnel interface only, adds explicit bypass routes for the WARP endpoints, the configured DNS servers and the physical gateway, and waits for the adapter address before reporting the tunnel up. If it exits unexpectedly it disables the physical adapters rather than leaving the machine half-routed; the next start re-enables them.

RIX also records the previous proxy values before changing them and restores them after an interrupted session. Its core process is managed with a Windows Job Object so child processes are closed with the app.

## 🍎 MACOS · MENU BAR

| Item | Details |
|:--|:--|
| Architectures | Apple silicon (`arm64`) and Intel (`x86_64`) |
| Minimum macOS | 11 |
| Shape | Menu-bar item; no Dock icon and no window |
| Transport | Core on `127.0.0.1:1819` (SOCKS5) and `1820` (HTTP) |
| System proxy | Optional, set and cleared with `networksetup` through the standard administrator prompt |
| Full Tunnel | **Not offered.** hev's utun path needs a Network Extension entitlement or root at launch; the build offers the proxy and says so instead of shipping a half-working tunnel |
| Signing | Ad-hoc signed, not notarised; a downloaded copy shows the usual "unidentified developer" prompt |

## 📱 IOS · SCAFFOLD

The iOS source tree builds only when Apple signing material is configured
(`APPLE_TEAM_ID`, `APPLE_CERT_P12_B64`, `APPLE_CERT_PASSWORD`,
`APPLE_PROVISION_PROFILE_B64`). Without those secrets the release workflow skips
the job and says so in the summary rather than publishing an unsigned `.ipa` iOS
will refuse to install. The scaffold uses a `NEPacketTunnelProvider` with the
same core and the same hev bridge as Android; what it needs to ship is an Apple
Developer account, not more code.

## 🧪 SYSTEM PROFILE

| Component | Technology / requirement |
|:--|:--|
| Android UI | Kotlin · Jetpack Compose · Material 3 |
| Native core | Rust-based upstream Aether core |
| Android tunnel | `VpnService` + `hev` tun2socks + local SOCKS5 |
| Windows client | .NET desktop application |
| Android minimum | Android 7.0 · API 24 |
| Released Android ABIs | `armeabi-v7a` · `arm64-v8a` · `x86_64` · Universal (both ARM) |
| Windows client | .NET 8 self-contained, WebView2 UI |
| Windows architectures | x64 · x86 · ARM64 |
| Windows minimum | Windows 10 1809 (build 17763) or newer |
| macOS architectures | `arm64` · `x86_64` |
| macOS minimum | macOS 11 |
| Updates | App and core checks against this repository, checksum-verified |
| License | AGPL-3.0-only |

## 🛠️ BUILD LAB

Everything is built by one workflow, `.github/workflows/release.yml`. It runs
Kotlin compile and unit tests first, then builds each native core and each
package in parallel, and only publishes after every architecture succeeded.

```bash
# Build everything and publish v1.0.10
gh workflow run release.yml -f release_tag=v1.0.10 -f publish=true

# Build everything, publish nothing (artifacts stay on the run)
gh workflow run release.yml -f release_tag=v1.0.10 -f publish=false
```

| Job | Runner | Produces |
|:--|:--|:--|
| `android-check` | Linux | Kotlin compile + unit tests |
| `android-native` | Linux | `libaether.so`, `libhev-socks5-tunnel.so` per ABI (ARMv7, ARM64, x86_64) |
| `android-apk` | Linux | Four signed APKs, ABI-verified with `apksigner` |
| `windows` | Windows | App + helper + core per RID, portable ZIP and installer, PE-verified |
| `macos` | macOS | `RIX.app` per architecture, zipped |
| `ios` | macOS | Only when Apple signing secrets exist |
| `release` | Linux | Renames, checksums, creates or updates the release |

Local Android build, when the native libraries are already present:

```bash
gradle :app:assembleRelease -PrixAbis=armeabi-v7a,arm64-v8a
```

Windows, one architecture at a time:

```powershell
./windows/scripts/build.ps1 -Runtime win-x64 -Version 1.0.10 -CoreDir core-win-x64 -Installer
```

macOS:

```bash
./macos/build.sh core-arm64 - dist/arm64 arm64
```

The workflow is the source of truth for versions, the pinned Aether commit
(`v2.4.0`, `d58f9d56…`) and hev (`2.19.3`).

## 🧯 MISSION SUPPORT

| Symptom | First thing to check |
|:--|:--|
| Nothing connects | Try **Iran · Resilient** or enable automatic protocol fallback; inspect the live log for each failed transport. |
| Stays on connecting, then errors | Read the last log lines: the tunnel may not have completed a real round trip or the core may not have opened its local port. |
| `tun2socks` stops | Reconnect and inspect the core log immediately before the stop event. |
| Proxy mode works, full tunnel does not | Check whether another Android `VpnService` is active and review split-tunnel app selection. |
| Works on Wi-Fi, not mobile data | Check UDP availability and whether the fallback reached MASQUE / HTTP-2. |
| Firefox does not use Windows proxy | Configure Firefox's proxy settings manually or point it to `127.0.0.1:1819`. |
| Battery drain | Try the **Low Power** preset and review keepalive and performance settings. |

## 🔐 PRIVACY / PERMISSIONS

The project documents that RIX has no account system, analytics SDK, ads, telemetry or crash-reporting service. Settings are stored locally. Android cleartext traffic is disabled in the manifest, and backup is disabled.

| Android permission | Purpose |
|:--|:--|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Network access and connectivity state |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the VPN service running when the app is in the background |
| `POST_NOTIFICATIONS` | Persistent VPN notification on Android 13+ |
| `WAKE_LOCK` | Keep the tunnel active while the device sleeps |

A VPN necessarily sends traffic to the configured upstream endpoint. Review the upstream [Aether project](https://github.com/CluvexStudio/Aether) and its policies to understand that part of the network path.

## 📁 PROJECT MAP

```text
RIX-AETHER/
├── .github/workflows/       One release workflow: Android, Windows, macOS, iOS
├── app/src/main/cpp/        JNI bridge and native build files
├── app/src/main/java/       Kotlin app, core, services and UI
├── docs/                    README artwork, architecture diagrams, release notes
├── ios/                     iOS scaffold (gated on Apple signing)
├── macos/                   Menu-bar client and bundle builder
├── windows/                 Windows desktop client, tunnel helper and installer
├── LICENSE                  AGPL-3.0-only
├── NOTICE                   attribution and trademark notices
├── SECURITY.md              the disclosed signing key, and what is being done
├── TRADEMARK.md             name and branding rules for redistributed builds
├── README.md                English project guide
└── README.fa.md             Persian project guide
```

## 🤝 CREDITS, LICENSE & NAMING

- **Developer:** [REZA-RIX](https://github.com/rix-reza)
- **Source repository:** [RIX-REZA / aether-private](https://github.com/RIX-REZA/aether-private)
- **Aether:** upstream Rust WARP / MASQUE core by [CluvexStudio](https://github.com/CluvexStudio/Aether).
- **hev-socks5-tunnel:** userspace TUN-to-SOCKS5 bridge.
- **Cloudflare WARP:** network service used by the upstream components.

RIX is a derivative work and is licensed under **AGPL-3.0-only**. See [LICENSE](LICENSE) and [NOTICE](NOTICE). The application itself is named **RIX**. The repository name identifies its integration context; it does not imply ownership of, or endorsement by, the upstream Aether project. The upstream naming and trademark policy applies; do not present Aether as the app's own brand without written permission from the relevant rights holder.

This project's own name and artwork are covered by [TRADEMARK.md](TRADEMARK.md), which also states what a redistribution has to change. Those requirements are the additional terms this project sets under AGPL section 7(b) (preserve the notices) and 7(e) (no trademark licence), and they are the reason a fork publishes under its own name rather than this one.

---

<div align="center">
  <strong>RIX-AETHER // BUILT BY REZA-RIX</strong><br>
  <sub>Built for networks that fight back.</sub><br><br>
  <a href="https://github.com/RIX-REZA/aether-private/stargazers">⭐ Star the project</a> ·
  <a href="https://github.com/RIX-REZA/aether-private/issues">🐛 Report an issue</a> ·
  <a href="https://github.com/RIX-REZA/aether-private/releases">🚀 View releases</a>
</div>
