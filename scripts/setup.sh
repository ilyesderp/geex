#!/usr/bin/env bash
# Configuración inicial del entorno local de GEEX (Linux / macOS / Git Bash).
#
# - Crea el archivo .env (ignorado por git) con secretos aleatorios generados en este equipo.
# - Nunca sobrescribe un .env existente: solo le añade las variables nuevas que le falten.
# - Activa los git hooks del repositorio (detección de secretos antes de cada commit).
set -euo pipefail

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
ENV_FILE="$RAIZ/.env"

secreto() { openssl rand -base64 "$1" | tr -d '\n'; }
contrasena() { openssl rand -base64 "$1" | tr -d '\n=' | tr '+/' '-_'; }
alfanumerico() { openssl rand -hex "$1" | tr 'a-f' 'A-F'; }

# Añade una variable al .env si todavía no está (versiones nuevas que necesitan más configuración)
anadir_si_falta() {
  if ! grep -q "^$1=" "$ENV_FILE"; then
    # Si la última línea no termina en salto de línea, se añade antes
    [[ -s "$ENV_FILE" && -n "$(tail -c1 "$ENV_FILE")" ]] && echo >> "$ENV_FILE"
    printf '%s=%s\n' "$1" "$2" >> "$ENV_FILE"
    echo "Añadida $1 al .env."
  fi
}

if [[ -f "$ENV_FILE" ]]; then
  echo "El archivo .env ya existe; se conservan sus valores."
else
  umask 077
  cat > "$ENV_FILE" <<EOF
# Generado por scripts/setup.sh — NO subir a git
GEEX_DB_NAME=geex
GEEX_DB_ADMIN_USER=geex_admin
GEEX_DB_ADMIN_PASSWORD=$(contrasena 24)
GEEX_DB_APP_PASSWORD=$(contrasena 24)
GEEX_JWT_SECRET=$(secreto 48)
GEEX_FRONTEND_URL=http://localhost:4200
EOF
  echo "Creado .env con secretos aleatorios."
fi

# Fase 1: almacén privado de archivos (SeaweedFS)
anadir_si_falta GEEX_S3_ACCESS_KEY "$(alfanumerico 10)"
anadir_si_falta GEEX_S3_SECRET_KEY "$(contrasena 30)"

git -C "$RAIZ" config core.hooksPath .githooks
echo "Git hooks activados (.githooks)."

if ! command -v gitleaks >/dev/null 2>&1; then
  echo "Aviso: gitleaks no está instalado. Instálalo para bloquear secretos antes de cada commit."
fi
