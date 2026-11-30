#!/usr/bin/env bash
# Fails if a built jar contains local settings or key files.
#   bash scripts/check-jar.sh            checks target/*.jar
#   bash scripts/check-jar.sh some.jar
set -euo pipefail
cd "$(dirname "$0")/.."
jars=("$@")
if [ ${#jars[@]} -eq 0 ]; then
  jars=(target/*.jar)
fi
for jar in "${jars[@]}"; do
  [ -f "$jar" ] || { echo "No jar at $jar; build it first" >&2; exit 2; }
  entries=$(unzip -Z1 "$jar")
  # An empty or unreadable listing must not pass.
  grep -q 'application\.properties$' <<<"$entries" || { echo "$jar has no application.properties" >&2; exit 2; }
  found=$(grep -E '(^|/)(application-(local|secret)[^/]*|\.env[^/]*|\.DS_Store|[^/]*\.(pem|key|p12|jks))$' <<<"$entries" || true)
  if [ -n "$found" ]; then
    echo "Sensitive files inside $jar:" >&2
    echo "$found" >&2
    exit 1
  fi
  echo "OK: no local settings or key files in $jar"
done
