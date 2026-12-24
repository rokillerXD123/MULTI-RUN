#!/usr/bin/env bash
# Copies the Multi Run overlay (the Kotlin files in bubble/) into BlackBox's app module,
# then applies the engine patches from patches/.
set -eu

DEST=BlackBox/app/src/main/java/com/multirun/bubble
mkdir -p "$DEST"
cp bubble/*.kt "$DEST/"
echo "copied $(ls bubble/*.kt | wc -l) Kotlin files to $DEST"

python3 scripts/apply_patches.py
