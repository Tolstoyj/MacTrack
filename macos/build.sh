#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
app="build/DroidPadNearby.app"
mkdir -p "$app/Contents/MacOS" build/ModuleCache
cp Info.plist "$app/Contents/Info.plist"
xcrun swiftc -parse-as-library -O -target "$(uname -m)-apple-macos13.0" -module-cache-path build/ModuleCache DroidPadNearby.swift -o "$app/Contents/MacOS/DroidPadNearby"
codesign --force --sign - "$app"
codesign --verify --strict "$app"
