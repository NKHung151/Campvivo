#!/bin/bash
# Sao lưu DB, giữ 7 bản gần nhất cho mỗi loại. Tham số: loại bản sao lưu (mặc định "daily").
#   Hằng ngày lúc 3h30 qua /etc/cron.d/campvivo-backup; deploy.sh gọi "backup.sh truoc-deploy" trước mỗi lần deploy.
set -euo pipefail
umask 077
kind=${1:-daily}
dir=/opt/campvivo/backup
out="$dir/$kind-$(date +%F_%H%M).sql.gz"
trap 'rm -f "$out.tmp"' EXIT
docker exec campvivo-full-db-1 pg_dump -U campvivo -d campvivo --clean --if-exists | gzip > "$out.tmp"
gzip -t "$out.tmp"
mv "$out.tmp" "$out"
ls -1t "$dir/$kind"-*.sql.gz | tail -n +8 | xargs -r rm -f
echo "Đã sao lưu: $out"
