#!/bin/bash
# builds the engine and model here and starts them on the live demo's server
# usage: scripts/deploy.sh
set -euo pipefail

cd "$(dirname "$0")/.."

server=azureuser@arbgraph.canadacentral.cloudapp.azure.com
ssh_options=(-i ~/.ssh/arbgraph -o StrictHostKeyChecking=accept-new)

echo "Building..."
# the server has an arm chip, same as a mac
docker build --quiet --platform linux/arm64 -t arbgraph-engine engine
docker build --quiet --platform linux/arm64 -t arbgraph-model model

echo "Copying to the server..."
docker save arbgraph-engine arbgraph-model | gzip -1 | ssh "${ssh_options[@]}" $server docker load
scp "${ssh_options[@]}" deploy/docker-compose.yml deploy/Caddyfile $server:

echo "Starting..."
ssh "${ssh_options[@]}" $server "docker compose up -d --remove-orphans && docker image prune -f"
