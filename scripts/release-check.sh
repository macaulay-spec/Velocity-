#!/usr/bin/env bash
set -euo pipefail

required=(
  VELOCITY_API_BASE_URL
  VELOCITY_KEYSTORE_PATH
  VELOCITY_KEYSTORE_PASSWORD
  VELOCITY_KEY_ALIAS
  VELOCITY_KEY_PASSWORD
)

for name in "${required[@]}"; do
  if [[ -z "${!name:-}" ]]; then
    echo "$name is required for a release bundle." >&2
    exit 2
  fi
done

if [[ "$VELOCITY_API_BASE_URL" != https://* ]]; then
  echo "VELOCITY_API_BASE_URL must use HTTPS." >&2
  exit 2
fi

if [[ ! -f "$VELOCITY_KEYSTORE_PATH" ]]; then
  echo "VELOCITY_KEYSTORE_PATH does not exist." >&2
  exit 2
fi

if [[ "${CONTENT_RIGHTS_CONFIRMED:-false}" != "true" ]]; then
  echo "CONTENT_RIGHTS_CONFIRMED=true is required after legal verification." >&2
  exit 2
fi

"$(dirname "$0")/quality-gate.sh"
./gradlew :app:bundleRelease --stacktrace

echo "Signed release bundle created."
