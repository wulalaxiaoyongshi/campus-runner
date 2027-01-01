#!/bin/bash
set -euo pipefail
[[ $(hostname) == campus-runner-server && $(id -un) == runner ]]
umask 077
d="$HOME/.local/share/campus_perf_a0"
db=campus_perf_mysql
cache=campus_perf_redis
net=campus_perf_net
if [[ ${queue_cache:-0} == 1 ]]; then
  cache=campus_perf_queue_redis
  # Use the same VM-wide counters as observe.py before starting or cloning.
  # Never block teardown, post-run inspection or log restoration.
  if [[ $1 == start || $1 == clone74 ]]; then
    swap_mib=$(awk '/^SwapTotal:/ {t=$2} /^SwapFree:/ {f=$2} END {print int((t-f)/1024)}' /proc/meminfo)
    psi=$(awk '/^some / {split($2,a,"="); print a[2]}' /proc/pressure/memory)
    if (( swap_mib > 200 )) || [[ $psi != 0.00 ]]; then
      echo "Queue guard: swapMiB=$swap_mib PSI_some_avg10=$psi" >&2
      exit 1
    fi
  fi
  [[ $(docker inspect -f '{{.State.Running}}' campus_perf_redis) == false ]]
fi
if [[ $1 == create ]]; then
  mkdir -p "$HOME/.local/share"
  mkdir -m 700 "$d"
  for item in root app redis marker; do openssl rand -hex 24 > "$d/$item"; done
  printf 'user default off\nuser campus_perf on #%s ~* &* +@all -@dangerous +info +keys\n' "$(printf %s "$(cat "$d/redis")" | sha256sum | cut -d' ' -f1)" > "$d/users.acl"
  chmod 444 "$d/root" "$d/users.acl"
fi
marker=$(cat "$d/marker")
[[ $marker =~ ^[a-f0-9]{48}$ ]]
label="campus.a0=$marker"
owned() { [[ $(docker "$1" ls --filter "label=$label" --format '{{.Name}}' 2>/dev/null | grep -Fx "$2") == "$2" ]]; }
check() {
  for c in "$db" "$cache"; do
    [[ $(docker inspect -f '{{index .Config.Labels "campus.a0"}}' "$c") == "$marker" ]]
    [[ $(docker inspect -f '{{.HostConfig.NetworkMode}}' "$c") == "$net" ]]
    [[ $(docker inspect -f '{{range .Mounts}}{{if eq .Type "volume"}}{{.Name}}{{end}}{{end}}' "$c") == "${c}_data" ]]
    owned volume "${c}_data"
  done
  owned network "$net"
}
sql() { docker exec -i "$db" sh -c 'export MYSQL_PWD=$(cat /run/a0-root); exec mysql -uroot --default-character-set=utf8mb4 -N -B campus_runner_perf'; }
redis() { printf '%s\n' "$(cat "$d/redis")" | docker exec -i "$cache" sh -c 'read -r REDISCLI_AUTH; export REDISCLI_AUTH; exec redis-cli --user campus_perf --raw "$@"' sh "$@"; }
case "$1" in
  create)
    docker network create --label "$label" "$net"
    for c in "$db" "$cache"; do docker volume create --label "$label" "${c}_data"; done
    docker run --pull never -d --name "$db" --hostname campus-perf-mysql --label "$label" --network "$net" --cpus 0.75 --memory 1g --memory-swap 1g -p 127.0.0.1:3307:3306 -v "${db}_data:/var/lib/mysql" -v "$d/root:/run/a0-root:ro" -e MYSQL_ROOT_PASSWORD_FILE=/run/a0-root -e MYSQL_DATABASE=campus_runner_perf mysql:8.0
    docker run --pull never -d --name "$cache" --label "$label" --network "$net" --cpus 0.25 --memory 192m --memory-swap 192m -p 127.0.0.1:6380:6379 -v "${cache}_data:/data" -v "$d/users.acl:/run/users.acl:ro" redis:7.2 redis-server --aclfile /run/users.acl --maxmemory 96mb --maxmemory-policy noeviction --appendonly yes
    check
    ;;
  start)
    if [[ $cache == campus_perf_queue_redis ]] && ! docker container inspect "$cache" >/dev/null 2>&1; then
      # All old logical DBs contain archival data. Use a new volume and the same loopback port.
      owned network "$net"
      owned volume "${db}_data"
      [[ $(docker inspect -f '{{index .Config.Labels "campus.a0"}}' "$db") == "$marker" ]]
      [[ $(docker inspect -f '{{index .Config.Labels "campus.a0"}}' campus_perf_redis) == "$marker" ]]
      [[ $(docker image inspect -f '{{.Id}}' redis:7.2) == "$(docker inspect -f '{{.Image}}' campus_perf_redis)" ]]
      ! docker volume inspect "${cache}_data" >/dev/null 2>&1 || exit 1
      [[ -z $(ss -ltnH 'sport = :6380') ]]
      docker volume create --label "$label" "${cache}_data"
      docker run --pull never -d --name "$cache" --label "$label" --network "$net" --cpus 0.25 --memory 192m --memory-swap 192m -p 127.0.0.1:6380:6379 -v "${cache}_data:/data" -v "$d/users.acl:/run/users.acl:ro" redis:7.2 redis-server --aclfile /run/users.acl --maxmemory 96mb --maxmemory-policy noeviction --appendonly yes
      for i in {1..30}; do if [[ $(redis ping) == PONG ]]; then break; fi; sleep 1; done
      [[ $(redis set a0:identity "$marker" NX) == OK ]]
    fi
    check
    docker start "$db" "$cache"
    ;;
  stop)
    check
    docker stop --timeout 90 "$cache" "$db"
    exit 0;;
  *) check;;
esac
[[ $(docker port "$db" 3306/tcp) == 127.0.0.1:3307 && $(docker port "$cache" 6379/tcp) == 127.0.0.1:6380 ]]
for i in {1..60}; do
  if [[ $(echo 'select @@port;' | sql 2>/dev/null) == 3306 && $(redis ping) == PONG ]]; then break; fi
  sleep 2
done
uuid=$(echo "select @@server_uuid where @@port=3306 AND @@hostname='campus-perf-mysql' AND database()='campus_runner_perf';" | sql)
[[ $uuid =~ ^[a-f0-9-]{36}$ ]]
if [[ $1 == create ]]; then
  echo "$uuid" > "$d/uuid"
  [[ $(redis set a0:identity "$marker" NX) == OK ]]
  printf "CREATE USER 'campus_perf'@'%%' IDENTIFIED BY '%s'; GRANT SELECT, INSERT, UPDATE ON \140campus\\_runner\\_perf\140.* TO 'campus_perf'@'%%';\n" "$(cat "$d/app")" | sql
fi
[[ $(cat "$d/uuid") == "$uuid" && $(redis get a0:identity) == "$marker" ]]
case "$1" in
  secrets) cat "$d/uuid" "$d/app" "$d/redis" "$d/marker";;
  clone74)
    target=$2
    [[ $target =~ ^perf74[a-f0-9]{8}[abh]$ ]]
    [[ $(echo "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND engine='InnoDB'" | sql) == 101 ]]
    [[ $(echo 'SELECT VERSION(),@@transaction_isolation' | sql) == $'8.0.46\tREPEATABLE-READ' ]]
    # Always create a new schema. Never import into an existing database.
    dump74() {
      docker exec "$db" sh -c 'export MYSQL_PWD=$(cat /run/a0-root); exec mysqldump -uroot --single-transaction --set-gtid-purged=OFF --no-tablespaces --skip-add-drop-table --skip-add-locks --skip-triggers --skip-comments --order-by-primary --hex-blob "$1"' sh "$1"
    }
    slot=
    for idx in {1..15}; do
      if [[ $(redis -n "$idx" dbsize) == 0 ]]; then slot=$idx; break; fi
    done
    [[ -n $slot ]]
    fingerprint=$(dump74 campus_runner_perf | sha256sum | cut -d' ' -f1)
    echo "CREATE DATABASE $target CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci" | sql
    dump74 campus_runner_perf | docker exec -i "$db" sh -c 'export MYSQL_PWD=$(cat /run/a0-root);exec mysql -uroot "$1"' sh "$target"
    [[ $(dump74 "$target" | sha256sum | cut -d' ' -f1) == "$fingerprint" ]]
    echo "GRANT SELECT,INSERT,UPDATE ON $target.* TO 'campus_perf'@'%'" | sql
    [[ $(redis -n "$slot" set a0:identity "$marker" NX) == OK ]]
    echo "$slot $fingerprint"
    ;;
  log-info)
    echo "SELECT @@global.innodb_print_all_deadlocks,@@log_error,UNIX_TIMESTAMP(),@@log_error_verbosity;" | sql
    ;;
  log-on|log-off)
    value=0
    if [[ $1 == log-on ]]; then value=1; fi
    echo "SET GLOBAL innodb_print_all_deadlocks=$value; SELECT @@global.innodb_print_all_deadlocks;" | sql
    ;;
  log-read)
    [[ $2 =~ ^[0-9]{10}$ ]]
    docker logs --since "$2" "$db" 2>&1
    ;;
  schema)
    if [[ $(echo 'SHOW TABLES;' | sql | wc -l) == 0 ]]; then
      printf '%s' "$ddl" | base64 -d | sql
    fi
    [[ $(echo 'SHOW TABLES;' | sql | wc -l) == 101 ]]
    echo 'SELECT VERSION(), DATABASE(), @@transaction_isolation; SHOW GRANTS FOR campus_perf;' | sql;;
  *)
    free -m
    docker stats --no-stream --format '{{.Name}} {{.CPUPerc}} {{.MemUsage}}'
    echo 'SELECT VERSION(), DATABASE(), @@server_uuid, @@transaction_isolation, @@port; SHOW GLOBAL STATUS WHERE Variable_name IN ("Com_select","Com_update","Com_insert","Innodb_row_lock_waits");' | sql
    redis info | grep -E '^(redis_version|used_memory_human|maxmemory_human|total_commands_processed|evicted_keys|db0):'
    printf 'appTokenCount='
    redis --scan --pattern '*:app:token:*' | wc -l;;
esac
