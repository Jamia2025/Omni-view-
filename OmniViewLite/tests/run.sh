#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
javac -d "$TMP" app/src/main/java/com/omniview/lite/Core.java tests/CoreTest.java
java -ea -cp "$TMP" com.omniview.lite.CoreTest
