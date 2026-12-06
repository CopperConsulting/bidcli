#!/bin/sh
# Toolchains installed under ~/.local (see README.md); add them if missing.
export PATH="$HOME/.local/jdk/bin:$HOME/.local/kotlin/bin:$PATH"
# Build bidcli.jar. Requires JDK 17+ and kotlinc on PATH (see README.md).
set -eu
cd "$(dirname "$0")"
KOTLINC="${KOTLINC:-kotlinc}"
"$KOTLINC" src/Main.kt -include-runtime -d bidcli.jar
echo "Built bidcli.jar"
