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
lipo "$exe" -verify_arch "$arch"
lipo "$app/runtime/Contents/Home/lib/server/libjvm.dylib" -verify_arch "$arch"
STARNEXUS_MAC_WINDOW_TEST=1 HOME="$lab/home" JAVA_TOOL_OPTIONS="-Duser.home=$lab/home" "$exe" >"$lab/start.log" 2>&1 &
pid=$!
for i in {1..90}; do
  if grep -q '^STARNEXUS_WINDOW_READY ' "$lab/start.log"; then break; fi
  if ! kill -0 "$pid" 2>/dev/null; then break; fi
  sleep 1
done
if ! grep '^STARNEXUS_WINDOW_READY ' "$lab/start.log"; then
  tail -n 24 "$lab/start.log"
  if kill -0 "$pid" 2>/dev/null; then
    jcmd "$pid" Thread.print | grep -A 18 -E '^"(main|AWT-EventQueue|AppKit Thread)' || true
  fi
  exit 1
fi
cat >"$lab/window.swift" <<'SWIFT'
import CoreGraphics
import Foundation
let pid = Int(CommandLine.arguments[1])!
for _ in 0..<5 {
    let windows = CGWindowListCopyWindowInfo(.optionOnScreenOnly, kCGNullWindowID) as? [[String:Any]] ?? []
    if let window = windows.first(where: {
        ($0["kCGWindowOwnerPID"] as? Int) == pid &&
        ($0["kCGWindowLayer"] as? Int) == 0 &&
        (($0["kCGWindowBounds"] as? [String:Any])?["Width"] as? Double ?? 0) > 300
    }), let number = window["kCGWindowNumber"] as? Int {
        print(number)
        exit(0)
    }
    Thread.sleep(forTimeInterval: 1)
}
exit(1)
SWIFT
if ! window=$(swift "$lab/window.swift" "$pid"); then
  echo '::notice::应用自检已通过，系统窗口枚举未确认，跳过截图。'
  window=""
fi
sleep 5
kill -0 "$pid"
mkdir -p build/mac-verified
# 仅捕获隔离构建机上已核实归属的应用窗口。没有录屏权限时跳过预览。
if [[ "${GITHUB_ACTIONS:-}" == true && "$window" =~ ^[0-9]+$ ]]; then
  if screencapture -x -o -l "$window" "$lab/preview.png" && test -s "$lab/preview.png"; then
    cp "$lab/preview.png" "build/mac-verified/StarNexus-$arch.png"
  else
    echo '::notice::当前构建机无法截取应用窗口，跳过预览。'
  fi
fi
name="$(basename "$dmg" .dmg)-$arch.dmg"
cp "$dmg" "build/mac-verified/$name"
(cd build/mac-verified && shasum -a 256 "$name" > "$name.sha256" && shasum -a 256 -c "$name.sha256")
