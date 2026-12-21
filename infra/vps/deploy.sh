#!/bin/bash
# Đưa bản mới lên VPS. GitHub Actions (.github/workflows/deploy-vps.yml) gửi mã nguồn dạng tar qua stdin:
#   git archive HEAD backend chatbot-service frontend infra docker-compose.*.yml | ssh <khoá deploy> root@VPS <commit>
# Khoá deploy trong authorized_keys bị khoá cứng vào script này (command="..."), không mở được shell.
# Các bước: sao lưu DB → chép mã mới → build lại phần thay đổi → khởi động lại → kiểm tra; lỗi thì quay về bản cũ.
# Không quay ngược được migration DB đã chạy; khi đó dùng bản sao lưu trong /opt/campvivo/backup.
set -euo pipefail

main() {
  local app=/opt/campvivo prev=/opt/campvivo-prev
  local compose=(docker compose -f docker-compose.full.yml -f docker-compose.vps.yml)
  local sha
  sha=$(printf %s "${SSH_ORIGINAL_COMMAND:-${1:-tay}}" | tr -cd 'a-zA-Z0-9' | cut -c1-40)

  exec 9>/run/campvivo-deploy.lock
  flock -n 9 || { echo "Đang có một lần deploy khác chạy"; exit 1; }

  # Biến toàn cục: trap EXIT chạy sau khi main đã kết thúc, không còn thấy biến local
  NEW_DIR=$(mktemp -d /opt/campvivo-new.XXXXXX)
  trap 'rm -rf "${NEW_DIR:-}"' EXIT
  local new=$NEW_DIR
  tar -x -m -C "$new"   # -m: không lấy giờ trong tar (đồng hồ máy gửi có thể lệch)
  [ -f "$new/docker-compose.full.yml" ] || { echo "Mã nguồn gửi lên không đầy đủ"; exit 1; }

  # Phần nào đổi thì build lại phần đó; đổi file compose thì làm lại tất cả; đổi Caddyfile thì khởi động lại Caddy.
  # Các script trong infra/vps chỉ cần chép lên, không phải build.
  local changed=() all=0 caddy=0
  differs() { ! diff -rq "$app/$1" "$new/$1" >/dev/null 2>&1; }
  for f in docker-compose.full.yml docker-compose.vps.yml; do differs "$f" && all=1; done
  { [ $all = 1 ] || differs infra/vps/Caddyfile; } && caddy=1
  { [ $all = 1 ] || differs backend; } && changed+=(backend)
  { [ $all = 1 ] || differs chatbot-service; } && changed+=(chatbot)
  { [ $all = 1 ] || differs frontend; } && changed+=(web)
  if [ ${#changed[@]} = 0 ] && [ $caddy = 0 ]; then
    restore_code "$new" "$app"
    chmod 700 "$app/infra/vps/"*.sh
    echo "$sha" > "$app/.deployed"
    echo "== Không có phần nào cần build lại, đã chép mã mới ($sha)"
    return 0
  fi
  echo "== Deploy $sha: ${changed[*]}$([ $caddy = 1 ] && echo ' caddy')"

  echo "== Sao lưu DB"
  "$app/infra/vps/backup.sh" truoc-deploy

  # Giữ bản đang chạy (mã + image) để quay lại nếu bản mới lỗi
  rsync -a --delete --exclude=/.env --exclude=/backup/ "$app/" "$prev/"
  local s
  for s in "${changed[@]}"; do docker tag "campvivo/$s:latest" "campvivo/$s:truoc-deploy"; done

  rsync -a --delete --exclude=/.env --exclude=/backup/ "$new/" "$app/"
  chmod 700 "$app/infra/vps/"*.sh
  cd "$app"

  # Build lần lượt từng phần: VPS chỉ có 4 GB RAM, build song song dễ hết bộ nhớ
  for s in "${changed[@]}"; do
    echo "== Build $s"
    if ! "${compose[@]}" build "$s"; then
      echo "Build $s lỗi, giữ nguyên bản đang chạy"
      for t in "${changed[@]}"; do docker tag "campvivo/$t:truoc-deploy" "campvivo/$t:latest"; done
      restore_code "$prev" "$app"
      exit 1
    fi
  done

  echo "== Khởi động lại: ${changed[*]}"
  [ ${#changed[@]} -gt 0 ] && "${compose[@]}" up -d --no-build "${changed[@]}"
  [ $caddy = 1 ] && "${compose[@]}" up -d --no-build caddy && "${compose[@]}" restart caddy

  if check_health; then
    echo "$sha" > "$app/.deployed"
    docker image prune -f >/dev/null
    docker builder prune -f --filter until=168h >/dev/null
    echo "== Xong: $sha"
  else
    echo "== Bản mới lỗi, quay về bản trước"
    for s in "${changed[@]}"; do docker tag "campvivo/$s:truoc-deploy" "campvivo/$s:latest"; done
    restore_code "$prev" "$app"
    [ ${#changed[@]} -gt 0 ] && "${compose[@]}" up -d --no-build "${changed[@]}"
    [ $caddy = 1 ] && "${compose[@]}" restart caddy
    check_health || echo "Bản trước cũng chưa lên, cần vào VPS kiểm tra"
    exit 1
  fi
}

restore_code() {
  rsync -a --delete --exclude=/.env --exclude=/backup/ "$1/" "$2/"
}

# Chờ backend, AI healthy rồi gọi thử qua HTTPS như người dùng
check_health() {
  local domain c ok
  domain=$(grep -E '^SITE_DOMAIN=' /opt/campvivo/.env | cut -d= -f2- | tr -d '"'"'"' \r')
  for _ in $(seq 1 60); do
    ok=1
    for c in campvivo-full-backend-1 campvivo-full-chatbot-1; do
      [ "$(docker inspect -f '{{.State.Health.Status}}' "$c" 2>/dev/null)" = healthy ] || ok=0
    done
    [ $ok = 1 ] && break
    sleep 5
  done
  [ $ok = 1 ] || { echo "Backend/AI không healthy sau 5 phút"; return 1; }
  for path in / /be/api/categories /ai/api/chatbot/status; do
    for _ in $(seq 1 12); do
      [ "$(curl -s -o /dev/null -m 30 -w '%{http_code}' "https://$domain$path")" = 200 ] && break
      sleep 5
    done
    [ "$(curl -s -o /dev/null -m 30 -w '%{http_code}' "https://$domain$path")" = 200 ] || { echo "Lỗi: https://$domain$path"; return 1; }
    echo "OK https://$domain$path"
  done
}

main "$@"
