#!/usr/bin/env bash
# Builds an unsigned-or-signed RIX .ipa.
#
#   ios/build.sh <core-binary> <output-dir>
#
# Signing is read from the environment, because it is the one thing that cannot
# be checked in:
#
#   RIX_TEAM_ID                 Apple Developer team identifier
#   RIX_SIGNING_IDENTITY        e.g. "Apple Distribution: Name (TEAMID)"
#   RIX_PROVISION_PROFILE_APP   path to the app's .mobileprovision
#   RIX_PROVISION_PROFILE_EXT   path to the extension's .mobileprovision
#
# Without those the script stops before xcodebuild: an unsigned .ipa installs
# on no device, and producing one only to have it rejected is worse than not
# producing it.
set -euo pipefail

core="${1:?usage: build.sh <core> <out-dir>}"
out="${2:-dist}"
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/.." && pwd)"

for need in RIX_TEAM_ID RIX_SIGNING_IDENTITY RIX_PROVISION_PROFILE_APP RIX_PROVISION_PROFILE_EXT; do
  if [ -z "${!need:-}" ]; then
    echo "::error::$need is not set; iOS signing material is required"
    exit 1
  fi
done

command -v xcodegen >/dev/null || { echo "::error::xcodegen is not installed"; exit 1; }

mkdir -p "$out"
cd "$here"
xcodegen generate

# The core and the Psiphon client ride inside the extension, which is what
# actually runs the tunnel.
ext="$here/PacketTunnel"
cp "$core" "$ext/aether"
chmod 0755 "$ext/aether"
if [ -d "$root/macos/pt" ]; then cp -R "$root/macos/pt" "$ext/pt"; fi

security create-keychain -p "" build.keychain
security default-keychain -s build.keychain
security unlock-keychain -p "" build.keychain

mkdir -p "$here/signing"
cp "$RIX_PROVISION_PROFILE_APP" "$here/signing/app.mobileprovision"
cp "$RIX_PROVISION_PROFILE_EXT" "$here/signing/ext.mobileprovision"

xcodebuild \
  -project RIX.xcodeproj \
  -scheme RIX \
  -configuration Release \
  -sdk iphoneos \
  -destination "generic/platform=iOS" \
  -archivePath "$out/RIX.xcarchive" \
  RIX_TEAM_ID="$RIX_TEAM_ID" \
  CODE_SIGN_IDENTITY="$RIX_SIGNING_IDENTITY" \
  PROVISIONING_PROFILE_SPECIFIER="" \
  archive

cat > "$out/ExportOptions.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>method</key><string>development</string>
  <key>signingStyle</key><string>manual</string>
  <key>teamID</key><string>$RIX_TEAM_ID</string>
  <key>stripSwiftSymbols</key><true/>
  <key>compileBitcode</key><false/>
</dict>
</plist>
PLIST

xcodebuild -exportArchive \
  -archivePath "$out/RIX.xcarchive" \
  -exportPath "$out/export" \
  -exportOptionsPlist "$out/ExportOptions.plist"

ipa=$(find "$out/export" -name '*.ipa' | head -1)
[ -n "$ipa" ] || { echo "::error::xcodebuild produced no .ipa"; exit 1; }
echo "built $ipa"
