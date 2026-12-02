#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 1 ]; then
  echo "Usage: $0 <path-to-backup.sql.gz>" >&2
  exit 1
fi

BACKUP_FILE="$1"
if [ ! -f "${BACKUP_FILE}" ]; then
  echo "Backup file not found: ${BACKUP_FILE}" >&2
  exit 1
fi

POSTGRES_USER="${POSTGRES_USER:-syllect}"
POSTGRES_DB="${POSTGRES_DB:-syllect}"

echo "Restoring PostgreSQL database '${POSTGRES_DB}' from ${BACKUP_FILE}..."
gunzip -c "${BACKUP_FILE}" | docker compose -f docker-compose.prod.yml exec -T postgres \
  psql -U "${POSTGRES_USER}" -d "${POSTGRES_DB}"

echo "Restore complete."
