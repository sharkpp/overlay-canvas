#!/bin/bash
# Host-side unit tests for the pure-Java model + JSON codec.
set -euo pipefail
export JAVA_HOME="$HOME/workspace/tools/jdk17"
export PATH="$JAVA_HOME/bin:$PATH"
PROJ="$HOME/workspace/overlay-canvas"
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
javac -encoding UTF-8 -d "$OUT" \
    "$PROJ/src/net/sharkpp/android/overlaycanvas/Json.java" \
    "$PROJ/src/net/sharkpp/android/overlaycanvas/Model.java" \
    "$PROJ/test/TestMain.java"
java -cp "$OUT" TestMain
