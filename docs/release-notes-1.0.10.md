# RIX-AETHER 1.0.10 — Android · Windows · macOS

RIX-AETHER is a censorship-resilience client built around the Aether tunnel core.
1.0.10 is a **fix release**. 1.0.9 shipped a Windows build whose settings,
scanner and update screens did nothing at all, and whose in-app core update
pointed at a repository that is not public. Both are corrected here.

Every artifact below is built from the `v1.0.10` source tree. SHA-256 checksums
are published in `SHA256SUMS.txt` and as a `<filename>.sha256` sidecar next to
every file.

**No standalone Aether core is published on this release.** The core is already
inside every app package, and the in-app core check reads upstream
`CluvexStudio/Aether`, which is public.

---

## What changed in 1.0.10

### The Windows UI works again

1.0.9 shipped `app.js` with a generated country list whose row separators were
not written, and whose `.split()` argument contained a raw newline. A single
syntax error in the script means WebView2 never evaluates it, so **no button on
any screen responded** and nothing rendered from state.

- `REGIONS_ALL` is regenerated: 249 ISO 3166-1 countries, `CODE|Persian|English`
  per line, `.trim().split('\n')`, matching the Android list exactly.
- `node --check app.js` passes, and a DOM smoke test dispatches `init` +
  `state`, walks every view, clicks every button and switch, and confirms the
  app posts `ready`, `save`, `connect`, `scanNow`, `probe`, `checkUpdate`,
  `coreUpdateCheck`, … with no exception.
- Windows: `dotnet test` 36/36; Android: `testDebugUnitTest` green.

### The core check points at upstream Aether

The core is not built by this project. Both platforms now read
`https://github.com/CluvexStudio/Aether/releases/latest` and download **inside
the app**; nobody has to open a browser.

- **Windows** — `CoreUpdate` reads upstream's `aether-windows-x86_64.zip`,
  fetches the published `.sha256`, extracts `aether.exe`, and swaps
  `core\aether.exe`, keeping `aether.exe.bak`. The running core is stopped
  first and restarted afterwards. Upstream ships a Windows core for **x86_64
  only**; on an ARM64 or x86 build the check answers honestly instead of
  offering a file that cannot run. (It previously read this project's own
  release, which does not carry a core.)
- **Android** — `Updater.checkCore` reads upstream for the version, and
  `installCore` downloads `libaether-<abi>.so`, verifies the SHA-256 sidecar
  and swaps it in app-private storage, applied on the next connect. **Upstream
  publishes no Android shared library** (`aether-android-*.tar.gz` contains a
  CLI executable, not `libaether.so`, and no `aether_*` JNI symbols), so there
  is currently nothing to download; the button reports that instead of failing
  silently. A clear error is shown when no asset exists. Rollback keeps
  `libaether.so.bak`.
- **Nothing standalone is published on this release**, and the release
  workflow no longer copies `aether-windows-*.exe` or `libaether-*.so` into the
  asset list.

> **Repository privacy.** The app check still reads this repository, which is
> **private**; an anonymous GitHub API call answers 404, which is reported as
> "the repository is private" and falls back to opening the release page. For
> in-app app updates to work without a signed-in account, make a release mirror
> public. The core check is unaffected, because upstream is public.

### Unchanged from 1.0.9

Everything in `docs/release-notes-1.0.9.md` still holds: real Windows Full
Tunnel with fail-closed kill switch; all five scan engines with per-mode
budgets; the TLS/SNI scanner; carrier profiles for MCI/Irancell/Rightel on
mobile; MASQUE/WireGuard stability work; 249 Psiphon regions with no `BETA`;
the aurora redesign; macOS (arm64 + x64, ad-hoc signed); iOS scaffold gated on
Apple signing secrets; Android signature v3 lineage so 1.0.10 installs over
1.0.9 without uninstalling; Full Tunnel remains **x64 only** on Windows.

---

## Assets

Android — `RIX-AETHER-Android-{ARMv7,ARM64,x86_64,Universal}.apk`
Windows — `RIX-AETHER-Windows-{x64,x86,ARM64}-{Portable.zip,Desktop-Setup.exe}`
macOS — `RIX-AETHER-macOS-{ARM64,x64}.zip`
`SHA256SUMS.txt` + `<file>.sha256` beside every file.

---

<!-- 1.0.9 notes retained below for reference -->
# RIX-AETHER 1.0.9 — Android · Windows · macOS

RIX-AETHER is a censorship-resilience client built around the Aether tunnel core.
1.0.9 is the first release that ships a real Windows Full Tunnel, every Android
architecture, both Windows architectures that exist in the field, and a macOS
build. All of it is produced by one workflow in this repository
(`.github/workflows/release.yml`) directly on GitHub Actions.

Every artifact below is built from the `v1.0.9` source tree. SHA-256 checksums
are published in `SHA256SUMS.txt` and as a `<filename>.sha256` sidecar next to
every file, because the in-app core updater downloads exactly one file and one
checksum.

---

## What changed in 1.0.9

### Windows Full Tunnel actually works

Full Tunnel is no longer experimental. The unelevated UI now starts
`RIX-Tunnel.exe` through a `runas` prompt; the helper — and only the helper —
owns Wintun, the routes and the firewall. The previous implementation added a
default route that was not scoped to the tunnel interface, so Windows kept
preferring the physical adapter: the tunnel came up and carried nothing.

- The physical adapter is found with `GetBestInterface` before the tunnel
  exists, so its address, gateway and metric are known rather than guessed.
- The default route is added **on the tunnel interface only**. WARP endpoints,
  the configured DNS servers and the physical gateway get explicit bypass
  routes with a lower metric, which is what stops the classic
  route-through-the-tunnel loop.
- The helper waits for the adapter to receive an address before it declares the
  tunnel up, instead of racing the driver.
- **Kill switch is fail-closed.** Windows cannot express this as a firewall
  rule that survives every profile change, so the helper disables the physical
  adapters on an unexpected drop and re-enables them on the next start. Traffic
  stops rather than leaking in the clear.
- `RIX-Tunnel.exe` engages the kill switch itself if it exits unexpectedly, so
  a crashed helper cannot leave the machine half-routed.

### All five scan engines work

Only Turbo appeared to work in 1.0.8, and the reason was a timeout, not the
engines. The core probes the edge *before* it opens its SOCKS5 listener, so the
time to first byte belongs to the scan mode: Turbo stops at the first candidate
that answers, while Ironclad opens a real tunnel and makes a real HTTP request
per candidate. 1.0.8 gave every mode the same 15-second window on Android and
the same 90-second window on Windows, which declared the slower engines dead
while they were still working.

- Android now uses a per-mode budget: Turbo 20 s, Balanced 35 s, Thorough 70 s,
  Verified 90 s, Ironclad 180 s to bind, with a matching probe budget afterwards.
- Windows applies the same idea to the supervisor's connect timeout (60 / 90 /
  150 / 180 / 300 seconds) and updates it when the mode changes.
- Every engine now has a one-line description in the UI saying what it costs
  and what it proves, in both languages, on both platforms.

### The scanner is real on both platforms

- Android probes every candidate with a TCP connect **and** a TLS handshake that
  includes SNI, because Cloudflare routes on SNI and a bare handshake made every
  address look dead. 200 real WARP/MASQUE addresses are bundled; the cache is
  invalidated when the pool changes (`CACHE_SCHEMA = 2`), and a cached winner is
  only trusted while it is still in the pool and still fresh.
- A metered connection caps the probe workers at 48 instead of 80, so the radio
  is not the bottleneck and the latency scores are not measuring the handset's
  own queue.
- The Windows cache filters candidates against the current pool on load, so an
  address from a previous version is never offered as a winner.

### MASQUE / WireGuard stability on mobile operators

A new `CarrierProfile` layer tunes the attempt for the operator it detects.
Hamrah-e Aval (MCI), Irancell, Rightel, Shatel, Asiatech and the generic case
each get a different keepalive, connect budget, probe budget and retry style.
The profile is applied to both the VPN service and the proxy service, and can be
switched off with **Smart carrier tuning** in settings.

On attempts after the first, Android also injects the scanned WARP edge as
`--peer` for MASQUE, which avoids spending the retry budget on the same blocked
endpoint that just failed.

### New interface

Both platforms move to the 1.0.9 “aurora” palette: a colder base, an
azure-to-deep-blue accent, and a lit rather than painted connect orb. The Android
orb is now a two-stop diagonal gradient with a sweep rail; the Windows sheet is
a second set of token values, so the light theme follows automatically.

### Updates from inside the app

- **Android:** an update card in settings checks GitHub for a newer app build and
  downloads a newer core. The core is verified against its published SHA-256,
  written to app-private storage, and loaded by the existing JNI bridge through
  a new path override on the next process start. A failed install rolls back.
- **Windows:** the same for the core (`aether.exe`, checksum-verified with a
  backup and rollback) plus an app update check. The check targets this
  repository; a private repository answers 404 anonymously, so the check falls
  back to opening the release page instead of pretending there is no release.

### Every architecture, rebuilt

| Platform | Architectures |
|---|---|
| Android | `armeabi-v7a`, `arm64-v8a`, `x86_64`, and a Universal APK containing both ARM ABIs |
| Windows | x64, x86, ARM64 — app, tunnel helper, portable ZIP and installer for each |
| macOS | Apple silicon (`arm64`) and Intel (`x86_64`) |

The Windows core is built for each Windows target from the pinned upstream
source, because a published x86_64 core cannot run inside an x86 or ARM64 app.
The release also publishes the raw cores (`aether-windows-*.exe`,
`libaether-<abi>.so`) for the in-app updater.

### Psiphon, everywhere

The full country list — 249 regions plus a popular subset — is selectable on both
Android and Windows, searchable in both. The `BETA` tag is gone: the chain is a
supported last hop, not an experiment.

### A smaller core

The Rust core is built with thin LTO, a bounded codegen-unit count and `opt-level
2` instead of the default release profile, and the unused transport features are
not compiled into the Android build. The result is a smaller `libaether.so` and
less work at start-up on low-end phones, with no change to the wire behaviour.

---

## Android

| Package | Architecture | Minimum Android |
|---|---|---|
| `RIX-AETHER-Android-ARMv7.apk` | 32-bit ARM (`armeabi-v7a`) | Android 7.0 (API 24) |
| `RIX-AETHER-Android-ARM64.apk` | 64-bit ARM (`arm64-v8a`) | Android 7.0 (API 24) |
| `RIX-AETHER-Android-x86_64.apk` | 64-bit x86 (`x86_64`) — emulators, ChromeOS | Android 7.0 (API 24) |
| `RIX-AETHER-Android-Universal.apk` | `arm64-v8a` + `armeabi-v7a` | Android 7.0 (API 24) |

Unsure which one: the Universal APK installs on every ARM device and contains
both ARM ABIs rather than silently omitting one.

Each APK contains the Aether core (`libaether.so`), the tun2socks engine
(`libhev-socks5-tunnel.so`), the JNI bridge (`librixjni.so`) and the Psiphon
Android library.

The signing key has been rotated. A v3 lineage links the old, disclosed
certificate (`DC:35:1A…`) to a new key held only as a repository secret
(`F9:EF:5A…`). Every APK carries both signatures so an existing 1.0.8
installation updates in place on Android 7–16; no uninstall is needed. See
`SECURITY.md`.

---

## Windows

| Package | Architecture | Contents |
|---|---|---|
| `RIX-AETHER-Windows-x64-Portable.zip` | x64 | App + core + Full Tunnel helper; run `RIX.exe` |
| `RIX-AETHER-Windows-x64-Desktop-Setup.exe` | x64 | Per-user installer |
| `RIX-AETHER-Windows-x86-Portable.zip` | x86 (32-bit) | Same, 32-bit |
| `RIX-AETHER-Windows-x86-Desktop-Setup.exe` | x86 (32-bit) | Same, 32-bit |
| `RIX-AETHER-Windows-ARM64-Portable.zip` | ARM64 | Same, Windows on ARM |
| `RIX-AETHER-Windows-ARM64-Desktop-Setup.exe` | ARM64 | Same, Windows on ARM |

The portable ZIP keeps settings, logs, the WebView profile and the Psiphon
identity in `data\` beside `RIX.exe`, so the folder moves or deletes as one unit.
The desktop installer is per-user, needs no administrator prompt for the normal
install path, and preserves settings across upgrade and uninstall/reinstall.

Full Tunnel is available in the **x64** packages. The helper needs an
administrator prompt the first time it is started, because Wintun and the routing
table are machine-wide; the UI itself stays unelevated. hev publishes a win64
build only, so the x86 and ARM64 packages run in proxy mode and the UI reports
Full Tunnel as unavailable instead of opening a mode that cannot work.

The Windows binaries are **not Authenticode-signed**: no code-signing certificate
is configured for this project. SmartScreen may warn. Verify the published
SHA-256 before running. No Defender, Smart App Control, WDAC or other Windows
security feature is disabled or bypassed.

---

## macOS

| Package | Architecture | Minimum macOS |
|---|---|---|
| `RIX-AETHER-macOS-ARM64.zip` | Apple silicon | macOS 11 |
| `RIX-AETHER-macOS-x64.zip` | Intel | macOS 11 |

A menu-bar app with the Aether core inside the bundle. It runs the core on
`127.0.0.1:1819` (SOCKS5) and can point the system SOCKS proxy at it; the
`networksetup` call goes through the standard administrator prompt and writes
nothing behind the system's back.

There is **no TUN mode on macOS** in this release. hev's macOS utun path needs a
Network Extension entitlement or root at launch, and a half-working tunnel is
worse than an honest proxy, so the build offers the proxy and says so.

The bundle is ad-hoc signed, not notarised: it runs locally, and a downloaded
copy shows the normal "unidentified developer" prompt. A distributed build needs
an Apple Developer ID and notarisation, and this release does not pretend to have
them.

---

## iOS

The iOS source tree is included and built by the workflow **only when Apple
signing material is configured** (`APPLE_TEAM_ID`, `APPLE_CERT_P12_B64`,
`APPLE_CERT_PASSWORD`, `APPLE_PROVISION_PROFILE_B64`). Without those secrets the
job is skipped and the step summary says so, rather than publishing an unsigned
`.ipa` that iOS will refuse to install.

The scaffold uses a `NEPacketTunnelProvider` with the same core and the same
hev bridge as Android; what it needs to become a shipped artifact is an Apple
Developer account, not code.

---

## Checksums

```bash
sha256sum -c SHA256SUMS.txt
```

Every asset has a `<filename>.sha256` sidecar as well. `SHA256SUMS.txt` in this
release is generated from the files actually uploaded, so it is the authoritative
list; the hashes are not repeated here because they are not known until the
build finishes.

## Verification performed by the workflow

- Kotlin compile and unit tests before any native work.
- Every APK's ABI contents are inspected after packaging; each contains only its
  declared architectures and all required libraries.
- APK signatures are verified with `apksigner`; the workflow refuses to package
  if signing material is tracked in git.
- PE headers of `RIX.exe`, `core\RIX-Tunnel.exe` and `core\aether.exe` are
  checked against the matrix architecture.
- The published Windows executable is run with `--selfcheck` on x64 and x86.
- The macOS bundle is built and zipped on a macOS runner.
- The Aether core is built from the pinned upstream commit for every target; no
  downloaded binary is repackaged as another architecture.

**Compatibility limitation:** packaging and static compatibility are verified on
the runners (Linux for Android, Windows Server for Windows, macOS for macOS). The
builds are not run on physical phones inside a filtered network, nor on physical
Windows or Mac hardware. Declared minimum versions are enforced by the manifest
and the installers.

## Source and security

- Repository: https://github.com/RIX-REZA/aether-private
- Security policy and signing-key disclosure: `SECURITY.md`
- License: `LICENSE`; third-party notices: `NOTICE`, and the core's `LICENSES`
  folder inside the Windows and macOS packages.

No API keys, tokens or private credentials are included in any artifact. The
release workflow uses only `secrets.GITHUB_TOKEN` and the repository's own
signing secrets.
