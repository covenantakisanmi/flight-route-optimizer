#!/usr/bin/env bash
# download-data.sh — Fetches aviation datasets into backend/src/main/resources/data/
#
# Usage:
#   ./download-data.sh          # download missing files only
#   ./download-data.sh --force  # re-download all files
#
# Datasets:
#   - earth_fix.dat   — X-Plane global navigation fixes (~100K waypoints)
#   - earth_nav.dat   — X-Plane navaids (VOR, NDB, ILS)
#   - airports.csv    — OurAirports worldwide airport database
#   - routes.dat      — OpenFlights airline route pairs
#   - airlines.dat    — OpenFlights airline directory

set -euo pipefail

DATA_DIR="backend/src/main/resources/data"
FORCE=false

if [[ "${1:-}" == "--force" ]]; then
    FORCE=true
    echo "Force mode: re-downloading all files."
fi

mkdir -p "$DATA_DIR"

download() {
    local url="$1"
    local dest="$2"
    local desc="$3"

    if [[ -f "$dest" && "$FORCE" == "false" ]]; then
        echo "[SKIP] $desc already exists at $dest"
        return 0
    fi

    echo "[DOWNLOAD] $desc → $dest"
    if curl -fSL --progress-bar -o "$dest.tmp" "$url"; then
        mv "$dest.tmp" "$dest"
        echo "[OK] $desc ($(wc -c < "$dest") bytes)"
    else
        rm -f "$dest.tmp"
        echo "[ERROR] Failed to download $desc from $url"
        return 1
    fi
}

echo "=== Flight Route Optimizer — Data Download ==="
echo ""

# X-Plane navigation fixes (global waypoints) — from GitHub mirror
download \
    "https://raw.githubusercontent.com/mcantsin/x-plane-navdata/master/earth_fix.dat" \
    "$DATA_DIR/earth_fix.dat" \
    "X-Plane global fixes (earth_fix.dat)"

# X-Plane navaids (VOR, NDB, ILS) — from GitHub mirror
download \
    "https://raw.githubusercontent.com/mcantsin/x-plane-navdata/master/earth_nav.dat" \
    "$DATA_DIR/earth_nav.dat" \
    "X-Plane navaids (earth_nav.dat)"

# OurAirports — worldwide airport database
download \
    "https://davidmegginson.github.io/ourairports-data/airports.csv" \
    "$DATA_DIR/airports.csv" \
    "OurAirports airports (airports.csv)"

# OpenFlights — airline routes
download \
    "https://raw.githubusercontent.com/jpatokal/openflights/master/data/routes.dat" \
    "$DATA_DIR/routes.dat" \
    "OpenFlights routes (routes.dat)"

# OpenFlights — airline directory
download \
    "https://raw.githubusercontent.com/jpatokal/openflights/master/data/airlines.dat" \
    "$DATA_DIR/airlines.dat" \
    "OpenFlights airlines (airlines.dat)"

echo ""
echo "=== Download complete ==="
echo "Files in $DATA_DIR:"
ls -lh "$DATA_DIR"/ | grep -v "^total" | grep -v "README"
