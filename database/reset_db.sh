#!/usr/bin/env bash
set -euo pipefail

DB_NAME="${1:-otel_db}"
DB_USER="${DB_USER:-otel_app}"
DB_PASS="${DB_PASS:-otel_app123}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

if [[ "$DB_NAME" != "otel_db" && "$DB_NAME" != "otel_db_test" ]]; then
  echo "Hata: Yalnızca 'otel_db' veya 'otel_db_test' sıfırlanabilir." >&2
  exit 1
fi

echo "-> [$DB_NAME] sıfırlanıyor..."
mysql -u"$DB_USER" -p"$DB_PASS" --default-character-set=utf8mb4 \
  -e "DROP DATABASE IF EXISTS \`$DB_NAME\`; CREATE DATABASE \`$DB_NAME\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"

for f in 01_schema.sql 02_functions_procedures.sql 03_triggers.sql 04_views.sql 05_seed.sql; do
  echo "-> Yükleniyor: $f"
  sed "s/otel_db/$DB_NAME/g" "$SCRIPT_DIR/$f" | mysql -u"$DB_USER" -p"$DB_PASS" --default-character-set=utf8mb4 "$DB_NAME"
done

echo "-> Tamamlandı. Rezervasyon sayısı:"
mysql -u"$DB_USER" -p"$DB_PASS" -N -e "SELECT COUNT(*) FROM \`$DB_NAME\`.rezervasyon;"
