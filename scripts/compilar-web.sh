#!/usr/bin/env bash
# Compila la versión web de FilmCraft desde su código Rust, con el parche de parches/,
# y la coloca en el proyecto Android. Sin el parche, la versión web 0.21.1 no exporta MP4.
#
#   scripts/compilar-web.sh [CARPETA_DE_TRABAJO]
#
# Necesita git, rustup con el objetivo wasm32-unknown-unknown y wasm-bindgen 0.2.129:
#   rustup target add wasm32-unknown-unknown
#   cargo install wasm-bindgen-cli --version 0.2.129 --locked
set -euo pipefail

TAG=v0.21.1
COMMIT=b2853f13f27f3bafdaf96666f9c5f121bf98f7df        # FilmCraft en esa etiqueta
LIBS=a4db799563c9ccd7217e1731ec34c58f6ba57248          # craft-libs que usa esa versión

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK="${1:-$ROOT/build/web}"
mkdir -p "$WORK"
WORK="$(cd "$WORK" && pwd)"
SRC="$WORK/filmcraft"

[[ -d "$SRC/.git" ]] || git clone --depth 1 --branch "$TAG" https://github.com/storytold/filmcraft "$SRC"
[[ "$(git -C "$SRC" rev-parse HEAD)" == "$COMMIT" ]] || { echo "error: $TAG ya no apunta a $COMMIT" >&2; exit 1; }

# Caché de Cargo propia: el parche modifica la copia descargada de craft-libs y así no toca la tuya.
export CARGO_HOME="$WORK/cargo-home"
export CARGO_TARGET_DIR="$WORK/target"
cd "$SRC"
cargo fetch --locked

aplicados=0
for dir in "$CARGO_HOME"/git/checkouts/craft-libs-*/"${LIBS:0:7}"; do
  [[ -d "$dir" ]] || continue
  for parche in "$ROOT"/parches/*.patch; do
    if git -C "$dir" apply --reverse --check "$parche" 2>/dev/null; then
      echo "Parche ya aplicado: $(basename "$parche")"
    else
      git -C "$dir" apply "$parche"
      echo "Parche aplicado: $(basename "$parche")"
    fi
  done
  grep -q 'cfg!(target_arch = "wasm32")' "$dir/crates/video/src/h264/encode/mod.rs"
  aplicados=$((aplicados + 1))
done
[[ $aplicados -eq 1 ]] || { echo "error: no encuentro la copia de craft-libs ${LIBS:0:7}" >&2; exit 1; }

# Cargo no vuelve a compilar una dependencia de git por cambiar sus archivos: se le obliga.
cargo clean --release --target wasm32-unknown-unknown -p craft-video 2>/dev/null || true
cargo xtask web

DIST="$CARGO_TARGET_DIR/web/dist"
cp LICENSE-APACHE LICENSE-MIT NOTICE "$DIST/"
find "$SRC" -name 'OFL*.txt' -exec cp {} "$DIST/" \;
bash "$ROOT/scripts/preparar-web.sh" --desde "$DIST"
