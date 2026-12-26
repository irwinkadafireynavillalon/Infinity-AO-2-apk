#!/usr/bin/env bash
# Prepara el entorno Google AI / Vertex en Termux sin guardar secretos en Git.
#
# Uso:
#   bash setup_infinity_env.sh            # crea config, pide claves y crea el venv
#   bash setup_infinity_env.sh --no-deps  # omite la instalación de paquetes Python
#   bash setup_infinity_env.sh --hook     # añade además el hook a ~/.bashrc y ~/.zshrc
#   bash setup_infinity_env.sh --force    # regenera google-cloud.env aunque exista
set -euo pipefail

CFG_DIR="${XDG_CONFIG_HOME:-$HOME/.config}/infinity"
ENV_FILE="$CFG_DIR/google-cloud.env"
SECRETS_FILE="$CFG_DIR/secrets.env"
VENV_DIR="${ALPHA_INFINITY_VENV:-$HOME/google-ai-termux/.venv}"
HOOK_MARKER="ALPHA_INFINITY_TERMUX_HOOK"

INSTALL_DEPS=1
INSTALL_HOOK=0
FORCE=0
for arg in "$@"; do
  case "$arg" in
    --no-deps) INSTALL_DEPS=0 ;;
    --hook)    INSTALL_HOOK=1 ;;
    --force)   FORCE=1 ;;
    -h|--help) sed -n '2,8p' "$0"; exit 0 ;;
    *) printf 'Argumento desconocido: %s\n' "$arg" >&2; exit 2 ;;
  esac
done

mkdir -p "$CFG_DIR"
chmod 700 "$CFG_DIR"

# --- Configuración sin secretos -------------------------------------------------
if [ -f "$ENV_FILE" ] && [ "$FORCE" -eq 0 ]; then
  printf 'Ya existe %s, no lo toco (usa --force para regenerarlo).\n' "$ENV_FILE"
else
  cat > "$ENV_FILE" <<'EOF'
# Generado por tools/termux/setup_infinity_env.sh — sin secretos.
# Las claves viven en ~/.config/infinity/secrets.env (chmod 600).
export GOOGLE_CLOUD_PROJECT="${GOOGLE_CLOUD_PROJECT:-exemplary-cave-zw2pc}"
export GOOGLE_CLOUD_PROJECT_2="${GOOGLE_CLOUD_PROJECT_2:-innate-portal-476114-k9}"
export GOOGLE_CLOUD_PROJECT_3="${GOOGLE_CLOUD_PROJECT_3:-kdf-studio}"
export GOOGLE_CLOUD_LOCATION="${GOOGLE_CLOUD_LOCATION:-us-central1}"

export GOOGLE_SERVICE_ACCOUNT_1="ais-gemini-key-2bf1f9cd46874a4@666903322934.iam.gserviceaccount.com"
export GOOGLE_SERVICE_ACCOUNT_2="lux@innate-portal-476114-k9.iam.gserviceaccount.com"
export GOOGLE_SERVICE_ACCOUNT_3="vertex-express@innate-portal-476114-k9.iam.gserviceaccount.com"
export GOOGLE_SERVICE_ACCOUNT_4="kdf-12@kdf-studio.iam.gserviceaccount.com"
export GOOGLE_SERVICE_ACCOUNT_5="llm-lux@innate-portal-476114-k9.iam.gserviceaccount.com"

export GOOGLE_ACCOUNT="${GOOGLE_ACCOUNT:-superluxmax@gmail.com}"
export ANDROID_PACKAGE="${ANDROID_PACKAGE:-com.aistudio.infinityaos.zuehgw}"
export GOOGLE_APPLICATION_CREDENTIALS="${GOOGLE_APPLICATION_CREDENTIALS:-$HOME/.config/infinity/vertex-runtime.json}"
EOF
  chmod 600 "$ENV_FILE"
  printf 'Escrito %s\n' "$ENV_FILE"
fi

# --- Secretos: se piden por terminal, nunca se escriben en el repo ---------------
if [ -f "$SECRETS_FILE" ]; then
  printf 'Ya existe %s, no lo toco.\n' "$SECRETS_FILE"
elif [ -t 0 ]; then
  printf '# Secretos locales. chmod 600. No lo subas a Git.\n' > "$SECRETS_FILE"
  chmod 600 "$SECRETS_FILE"
  for name in GOOGLE_API_KEY GEMINI_API_KEY ALPHA_INFINITY_TOKEN_AQ; do
    printf '%s (Enter para omitir): ' "$name" >&2
    value=""
    read -rs value || true
    printf '\n' >&2
    if [ -n "$value" ]; then
      printf '%s=%s\n' "$name" "$value" >> "$SECRETS_FILE"
    fi
  done
else
  cat > "$SECRETS_FILE" <<'EOF'
# Secretos locales. chmod 600. No lo subas a Git.
GOOGLE_API_KEY=
GEMINI_API_KEY=
ALPHA_INFINITY_TOKEN_AQ=
EOF
  chmod 600 "$SECRETS_FILE"
  printf 'Escrito %s vacío: rellénalo o vuelve a ejecutar en una terminal interactiva.\n' "$SECRETS_FILE"
fi

# --- Dependencias Python --------------------------------------------------------
if [ "$INSTALL_DEPS" -eq 1 ]; then
  if ! command -v python >/dev/null 2>&1; then
    printf 'Falta python. Instálalo con: pkg install -y python\n' >&2
    exit 1
  fi
  python -m venv "$VENV_DIR"
  "$VENV_DIR/bin/pip" install --upgrade pip setuptools wheel
  "$VENV_DIR/bin/pip" install --upgrade "google-cloud-aiplatform>=1.114.0"
  printf 'Venv listo en %s\n' "$VENV_DIR"
fi

# --- Hook opcional e idempotente en los rc --------------------------------------
if [ "$INSTALL_HOOK" -eq 1 ]; then
  block="
# >>> $HOOK_MARKER >>>
if [ -f \"$ENV_FILE\" ]; then set -a; . \"$ENV_FILE\"; set +a; fi
if [ -f \"$SECRETS_FILE\" ]; then set -a; . \"$SECRETS_FILE\"; set +a; fi
if [ -z \"\${VIRTUAL_ENV:-}\" ] && [ -f \"$VENV_DIR/bin/activate\" ]; then . \"$VENV_DIR/bin/activate\"; fi
# <<< $HOOK_MARKER <<<
"
  for rc in "$HOME/.bashrc" "$HOME/.zshrc"; do
    [ -f "$rc" ] || continue
    if grep -q "$HOOK_MARKER" "$rc"; then
      printf 'Hook ya presente en %s\n' "$rc"
      continue
    fi
    printf '%s\n' "$block" >> "$rc"
    printf 'Hook añadido a %s\n' "$rc"
  done
fi

# --- Resumen (sin imprimir valores de claves) -----------------------------------
set -a
. "$ENV_FILE"
if [ -f "$SECRETS_FILE" ]; then
  . "$SECRETS_FILE"
fi
set +a

key_state="no"
if [ -n "${GOOGLE_API_KEY:-}" ]; then
  key_state="sí"
fi

printf '\nConfiguración lista.\n'
printf 'Proyecto: %s\n' "${GOOGLE_CLOUD_PROJECT:-}"
printf 'Cuenta: %s\n' "${GOOGLE_ACCOUNT:-}"
printf 'Paquete Android: %s\n' "${ANDROID_PACKAGE:-}"
printf 'Venv: %s\n' "$VENV_DIR"
printf 'GOOGLE_API_KEY cargada: %s\n' "$key_state"
