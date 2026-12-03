#!/usr/bin/env bash
set -euo pipefail

OUT_ZIP="${1:-ai-mobile-agent-2.0-source.zip}"

zip -r "$OUT_ZIP" \
  app/src \
  app/build.gradle.kts \
  app/proguard-rules.pro \
  build.gradle.kts \
  settings.gradle.kts \
  gradle.properties \
  gradle \
  netlify-companion \
  scripts \
  README.md \
  .env.example \
  metadata.json \
  -x "*/build/*" "*/.gradle/*" "*.keystore" ".env"

echo "Created clean source package: $OUT_ZIP"
