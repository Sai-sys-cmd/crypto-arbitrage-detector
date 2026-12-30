#!/bin/bash
# runs the recordings through the detector and saves the results
# usage: scripts/replay.sh [stop time, like 2026-12-28T04:00:00Z]
set -euo pipefail

cd "$(dirname "$0")/.."
data_dir="$PWD/data"

echo "Building..."
(cd engine && ./gradlew --quiet bootJar)
cp engine/build/libs/engine-0.1.0.jar "$data_dir/replay.jar"

# caffeinate keeps the mac awake
caffeinate -is java -Xmx2g -jar "$data_dir/replay.jar" \
  --spring.profiles.active=replay \
  --recorder.directory="$data_dir/raw" \
  --replay.until="${1:-}"
