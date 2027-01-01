#!/bin/bash
# starts the database, model, engine and dashboard, ctrl+c stops them
# usage: scripts/dev.sh
set -euo pipefail

cd "$(dirname "$0")/.."
mkdir -p data

echo "Building..."
docker compose up -d --wait postgres
(cd engine && ./gradlew --quiet bootJar)
cp engine/build/libs/engine-0.1.0.jar data/dev.jar

trap 'kill $(jobs -p) 2>/dev/null || true' EXIT

(cd model && exec .venv/bin/uvicorn arbitrage_model.scorer:app --log-level warning) &
java -Xmx1g -jar data/dev.jar >data/dev.log 2>&1 &

# the page can't show anything until the engine answers
until curl -sf -o /dev/null localhost:8080/api/stats; do
  if ! kill -0 $!; then
    tail -5 data/dev.log
    exit 1
  fi

  sleep 0.5
done

cd dashboard
npm install --silent
npm run dev -- "$@"
