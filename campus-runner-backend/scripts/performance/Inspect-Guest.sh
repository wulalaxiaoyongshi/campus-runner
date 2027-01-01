#!/usr/bin/env bash
# Run inside the Linux guest. No login, Docker mutation or container exec.
set -eu
printf 'guest user=%s vcpu=%s\n' "$(id -un)" "$(nproc)"
uname -sr
ip -brief -4 address show scope global
free -m
df -h /
if [ -r /etc/ssh/ssh_host_ed25519_key.pub ]; then
    ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub | awk '{print "SSH host fingerprint", $2}'
fi
printf '\nRelevant TCP listeners\n'
ss -H -lnt | awk '$4 ~ /:(22|3306|3307|6379|6380|9876|10911)$/ {print $4}'
if ! docker version --format 'Docker server {{.Server.Version}}'; then
    echo 'Docker access unavailable to current user.'
    exit 1
fi
docker_root=$(docker info --format '{{.DockerRootDir}}')
if [ -d "$docker_root" ]; then df -h "$docker_root"; fi
docker ps -a --format '{{.Names}} {{.Image}} {{.Status}} {{.Ports}}'
docker stats --no-stream --format '{{.Name}} CPU={{.CPUPerc}} memory={{.MemUsage}}'
docker volume ls --format '{{.Name}}' | awk '/^campus_perf_/ {print "existing performance volume", $1}'
docker network ls --format '{{.Name}}' | awk '/^campus_perf_/ {print "existing performance network", $1}'
docker image ls --format '{{.Repository}}:{{.Tag}}' | awk '/(^|\/)(mysql|redis|rocketmq):/'
