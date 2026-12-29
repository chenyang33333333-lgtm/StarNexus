#!/bin/bash
# 只在独立的 macOS 构建机运行，不向“应用程序”目录安装。
set -euo pipefail
arch=$1
test "$(uname -m)" = "$arch"
files=(composeApp/build/compose/binaries/main/dmg/StarNexus-*.dmg)
test "${#files[@]}" = 1
dmg=${files[0]}
hdiutil verify "$dmg"
lab=$(mktemp -d)
mount="$lab/volume"
mkdir "$mount" "$lab/home"
pid=
cleanup() {
  if [[ -n "$pid" ]]; then
    kill "$pid" 2>/dev/null || true
    wait "$pid" || true
  fi
  hdiutil detach "$mount"
}
hdiutil attach -readonly -nobrowse -mountpoint "$mount" "$dmg"
trap cleanup EXIT
app="$mount/StarNexus.app/Contents"
plist="$app/Info.plist"
plutil -lint "$plist"
test "$(plutil -extract CFBundleIdentifier raw "$plist")" = zed.rainxch.githubstore
test "$(plutil -extract CFBundleExecutable raw "$plist")" = StarNexus
icon=$(plutil -extract CFBundleIconFile raw "$plist")
test -f "$app/Resources/$icon" || icon="$icon.icns"
iconutil -c iconset "$app/Resources/$icon" -o "$lab/StarNexus.iconset"
test -s "$lab/StarNexus.iconset/icon_256x256.png"
exe="$app/MacOS/StarNexus"
lipo -verify_arch "$arch" "$exe"
lipo -verify_arch "$arch" "$app/runtime/Contents/Home/lib/server/libjvm.dylib"
HOME="$lab/home" JAVA_TOOL_OPTIONS="-Duser.home=$lab/home" "$exe" >"$lab/start.log" 2>&1 &
pid=$!
cat >"$lab/window.swift" <<'SWIFT'
import CoreGraphics
import Foundation
let pid = Int(CommandLine.arguments[1])!
for _ in 0..<60 {
    let windows = CGWindowListCopyWindowInfo(.optionOnScreenOnly, kCGNullWindowID) as? [[String:Any]] ?? []
    if windows.contains(where: {
        ($0["kCGWindowOwnerPID"] as? Int) == pid &&
        ($0["kCGWindowLayer"] as? Int) == 0 &&
        (($0["kCGWindowBounds"] as? [String:Any])?["Width"] as? Double ?? 0) > 300
    }) { exit(0) }
    Thread.sleep(forTimeInterval: 1)
}
exit(1)
SWIFT
if ! swift "$lab/window.swift" "$pid"; then
  tail -n 24 "$lab/start.log"
  exit 1
fi
sleep 5
kill -0 "$pid"
mkdir -p build/mac-verified
name="$(basename "$dmg" .dmg)-$arch.dmg"
cp "$dmg" "build/mac-verified/$name"
(cd build/mac-verified && shasum -a 256 "$name" > "$name.sha256" && shasum -a 256 -c "$name.sha256")
