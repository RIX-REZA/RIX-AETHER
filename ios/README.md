# RIX for iOS

A `NETunnelProviderManager` app plus a `NEPacketTunnelProvider` extension, using
the same Aether core and the same hev bridge as Android.

## Status

Scaffold, and labelled as one. The extension configures a tunnel, starts the
bundled core and reports state; the one missing piece is handing the utun file
descriptor to hev, whose iOS entry point expects an fd. That is why no `.ipa` is
published yet.

There is a second, harder gate: iOS installs an app only if it is signed with an
Apple Developer certificate and a provisioning profile that carries the
`packet-tunnel-provider` entitlement. Those cannot be generated in CI, so the
release workflow runs the iOS job only when four secrets exist:

| Secret | Meaning |
|---|---|
| `APPLE_TEAM_ID` | Apple Developer team identifier |
| `APPLE_CERT_P12_B64` | base64 of the distribution certificate (.p12) |
| `APPLE_CERT_PASSWORD` | password for that .p12 |
| `APPLE_PROVISION_PROFILE_B64` | base64 of the extension's provisioning profile |

Without them the job is skipped and says so in the step summary. It does not
publish an unsigned `.ipa` that iOS will refuse to install.

## Layout

```text
ios/
├── project.yml                  XcodeGen definition (the project is generated)
├── RIX/
│   ├── RIXApp.swift             app shell and NETunnelProviderManager controller
│   ├── Info.plist
│   └── RIX.entitlements         packet-tunnel-provider
├── PacketTunnel/
│   ├── PacketTunnelProvider.swift
│   ├── Info.plist
│   └── PacketTunnel.entitlements
└── build.sh                     xcodegen → xcodebuild archive → .ipa
```

## Build

```bash
./ios/build.sh path/to/aether-arm64 dist
```

`xcodegen` and a full Xcode toolchain are required. The script stops before
`xcodebuild` when the signing variables above are missing, because an unsigned
archive cannot be installed on a device.
