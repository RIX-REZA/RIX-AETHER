#!/usr/bin/env bash
# Builds RIX.app for macOS.
#
#   macos/build.sh <core-binary> <pt-directory-or-empty> <output-directory>
#
# The result is a self-contained bundle: the menu-bar app in Contents/MacOS,
# the Aether core and its optional Psiphon client in Contents/Resources/core.
# It is ad-hoc signed, which is enough for a local run; a distributed build
# needs a Developer ID identity and notarisation, and the release notes say so
# instead of pretending otherwise.
set -euo pipefail

core="${1:?usage: build.sh <core> <pt-dir|-> <out-dir> [arch]}"
pt="${2:--}"
out="${3:-dist}"
arch="${4:-$(uname -m)}"

here="$(cd "$(dirname "$0")" && pwd)"
app="$out/RIX.app"

rm -rf "$app"
mkdir -p "$app/Contents/MacOS" "$app/Contents/Resources/core"

echo "compiling the menu-bar app"
swiftc -O \
  -target "$arch-apple-macos11.0" \
  -framework AppKit \
  "$here/RIX/main.swift" \
  -o "$app/Contents/MacOS/RIX"

cat > "$app/Contents/Info.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>CFBundleName</key><string>RIX</string>
  <key>CFBundleDisplayName</key><string>RIX</string>
  <key>CFBundleIdentifier</key><string>com.rix.vpn.macos</string>
  <key>CFBundleExecutable</key><string>RIX</string>
  <key>CFBundlePackageType</key><string>APPL</string>
  <key>CFBundleShortVersionString</key><string>${RIX_VERSION:-1.0.10}</string>
  <key>CFBundleVersion</key><string>${RIX_BUILD:-10}</string>
  <key>LSMinimumSystemVersion</key><string>11.0</string>
  <key>LSUIElement</key><true/>
  <key>NSHighResolutionCapable</key><true/>
</dict>
</plist>
PLIST

install -m 0755 "$core" "$app/Contents/Resources/core/aether"
if [ "$pt" != "-" ] && [ -d "$pt" ]; then
  cp -R "$pt" "$app/Contents/Resources/core/pt"
fi

# Ad-hoc signature. Without it Gatekeeper reports the bundle as damaged after
# a download even when the user asked for it; with it, the "unidentified
# developer" prompt is the worst that happens.
codesign --force --deep --sign - "$app" >/dev/null 2>&1 || \
  echo "warning: ad-hoc codesign failed; the app still runs locally"

echo "built $app"
