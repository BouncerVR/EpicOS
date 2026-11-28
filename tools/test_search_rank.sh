#!/usr/bin/env bash
# Compiles the drawer search ranking rules on the plain JVM and runs its checks.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="${TMPDIR:-/tmp}/zenith-rank-test"
rm -rf "$OUT"
mkdir -p "$OUT"
javac -encoding UTF-8 --release 8 -nowarn -d "$OUT" \
  "$ROOT/app/src/main/java/com/bouncerz/ui/SearchRank.java" \
  "$ROOT/tools/SearchRankTest.java"
java -cp "$OUT" com.bouncerz.ui.SearchRankTest
