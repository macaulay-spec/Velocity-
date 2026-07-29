#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if grep -R --exclude-dir=.git --exclude='*.example' -nE 'zst_[A-Za-z0-9]{20,}' .; then
  echo "A ZST credential appears to be committed." >&2
  exit 1
fi

echo "Running gateway tests..."
(cd backend && npm test)

if ! command -v java >/dev/null 2>&1; then
  echo "JDK 17 is required for Android verification." >&2
  exit 2
fi

if [[ -z "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}" ]]; then
  echo "ANDROID_HOME or ANDROID_SDK_ROOT is required for Android verification." >&2
  exit 2
fi

echo "Running Android unit tests, lint, and debug assembly..."
./gradlew test lint :app:assembleDebug --stacktrace

echo "All available quality gates passed."
