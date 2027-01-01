#!/usr/bin/env bash
# Read-only inventory. Do not print environment, process arguments or application payloads.
set -euo pipefail
test "$(id -un)" = runner
test "$(hostname)" = campus-runner-server
free -m
docker ps -a --format '{{.Names}} {{.Image}} {{.Status}} {{.Networks}}'
docker stats --no-stream --format '{{.Name}} {{.CPUPerc}} {{.MemUsage}}'
services=(rocketmq-dashboard rocketmq-broker rocketmq-namesrv campus-ollama campus-qdrant)
for name in "${services[@]}"; do
    docker inspect --format '{{.Name}} project={{index .Config.Labels "com.docker.compose.project"}} depends={{index .Config.Labels "com.docker.compose.depends_on"}} autoRemove={{.HostConfig.AutoRemove}} restart={{.HostConfig.RestartPolicy.Name}}' "$name"
done

# Docker NAT can bypass the host socket list. Inspect each target network namespace as well.
for pass in 1 2 3; do
    date -u +%FT%TZ
    ss -H -nt state established | awk '
        $3 ~ /:(9876|10909|10911|10912|18080|11434|6333|6334)$/ ||
        $4 ~ /:(9876|10909|10911|10912|18080|11434|6333|6334)$/ {n++}
        END {print "host established", n+0}'
    for name in "${services[@]}"; do
        if count=$(docker exec "$name" cat /proc/net/tcp /proc/net/tcp6 |
            awk '$4 == "01" {n++} END {print n+0}'); then
            printf '%s established=%s\n' "$name" "$count"
        else
            printf '%s established=unknown\n' "$name"
        fi
    done
    if (( pass < 3 )); then sleep 3; fi
done
