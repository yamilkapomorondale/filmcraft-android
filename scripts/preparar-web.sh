#!/usr/bin/env bash
# Coloca la versión web de FilmCraft dentro del proyecto Android.
#
#   scripts/preparar-web.sh                 descarga la versión web oficial y comprueba su SHA-256
#   scripts/preparar-web.sh --desde CARPETA usa una compilada por ti desde el código Rust
#                                           (en el repo de FilmCraft: cargo xtask web → target/web/dist)
set -euo pipefail

VERSION=0.21.1
SHA256=76ac2218397c3a1452dd3b9c7f434be1040820e9d4eff0d6c25f272276200854

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WWW="$ROOT/app/src/main/assets/www"
ICONS="$ROOT/app/src/main/res/mipmap-xxxhdpi"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

if [[ "${1:-}" == "--desde" ]]; then
  SITE="${2:?falta la carpeta de la compilación web}"
else
  NAME="filmcraft-web-$VERSION"
  curl -fSL --retry 3 -o "$TMP/$NAME.zip" \
    "https://github.com/storytold/filmcraft/releases/download/v$VERSION/$NAME.zip"
  echo "$SHA256  $TMP/$NAME.zip" | sha256sum -c -
  unzip -q "$TMP/$NAME.zip" -d "$TMP"
  SITE="$TMP/$NAME"
fi

for f in index.html filmcraft_web.js filmcraft_web_bg.wasm favicon.png; do
  [[ -f "$SITE/$f" ]] || { echo "error: falta $SITE/$f" >&2; exit 1; }
done

rm -rf "$WWW"
mkdir -p "$WWW" "$ICONS"
cp -R "$SITE/." "$WWW/"
rm -f "$WWW/_headers" "$WWW/.htaccess"   # reglas para servidores web; aquí no se usan
cp "$WWW/favicon.png" "$ICONS/ic_launcher.png"
echo "Versión web lista en app/src/main/assets/www"
