#!/usr/bin/env bash
set -euo pipefail

BACKUP_DIR="${1:-./backups}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT_FILE="${BACKUP_DIR}/syllect-${TIMESTAMP}.sql.gz"

mkdir -p "${BACKUP_DIR}"

POSTGRES_USER="${POSTGRES_USER:-syllect}"
POSTGRES_DB="${POSTGRES_DB:-syllect}"

echo "Creating compressed PostgreSQL backup at ${OUT_FILE}..."
docker compose -f docker-compose.prod.yml exec -T postgres \
  pg_dump -U "${POSTGRES_USER}" -d "${POSTGRES_DB}" --clean --if-exists | gzip -9 > "${OUT_FILE}"

echo "Backup complete: ${OUT_FILE}"
