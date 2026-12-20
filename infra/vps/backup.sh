#!/bin/bash
# Sao lưu DB mỗi ngày, giữ 7 bản gần nhất. Cài trên VPS: /etc/cron.d/campvivo-backup
set -euo pipefail
umask 077
dir=/opt/campvivo/backup
out="$dir/daily-$(date +%F).sql.gz"
trap 'rm -f "$out.tmp"' EXIT
docker exec campvivo-full-db-1 pg_dump -U campvivo -d campvivo --clean --if-exists | gzip > "$out.tmp"
gzip -t "$out.tmp"
mv "$out.tmp" "$out"
ls -1t "$dir"/daily-*.sql.gz | tail -n +8 | xargs -r rm -f
