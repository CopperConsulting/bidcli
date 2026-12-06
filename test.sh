#!/bin/sh
# Toolchains installed under ~/.local (see README.md); add them if missing.
export PATH="$HOME/.local/jdk/bin:$HOME/.local/kotlin/bin:$PATH"
# Run bidcli.jar against fixtures and diff output against expected files.
# Exit non-zero on any mismatch. Requires bidcli.jar (run ./build.sh first).
set -eu
cd "$(dirname "$0")"
JAR="bidcli.jar"
FIX="tests/fixtures/bids.csv"
if [ ! -f "$JAR" ]; then echo "error: $JAR not found — run ./build.sh first" >&2; exit 1; fi
JAVA="${JAVA:-java}"
fail=0
run_case() {
  name="$1"; shift
  expected="tests/expected/$name.txt"
  actual="$(mktemp)"
  # shellcheck disable=SC2086
  "$JAVA" -jar "$JAR" --file "$FIX" --as-of 2026-12-07 "$@" > "$actual" 2>&1 || { echo "FAIL $name: non-zero exit"; cat "$actual"; fail=1; rm -f "$actual"; return; }
  if diff -u "$expected" "$actual" > /dev/null; then
    echo "PASS $name"
  else
    echo "FAIL $name: output differs from $expected"
    diff -u "$expected" "$actual" || true
    fail=1
  fi
  rm -f "$actual"
}
run_case all
run_case status-open --status open
run_case due-within-5 --due-within 5
run_case status-open-due-5 --status open --due-within 5
run_case no-match --status closed --due-within 2
# --- live (JSON) mode ---
run_json_case() {
  name="$1"; shift
  expected="tests/expected/$name.txt"
  actual="$(mktemp)"
  "$JAVA" -jar "$JAR" --data tests/fixtures/bids.json --as-of 2026-12-07 "$@" > "$actual" 2>&1 || { echo "FAIL $name: non-zero exit"; cat "$actual"; fail=1; rm -f "$actual"; return; }
  if diff -u "$expected" "$actual" > /dev/null; then
    echo "PASS $name"
  else
    echo "FAIL $name: output differs from $expected"
    diff -u "$expected" "$actual" || true
    fail=1
  fi
  rm -f "$actual"
}
run_json_case json-all
run_json_case json-status-target --status target
run_json_case json-due-5 --due-within 5
run_json_case json-no-match --status open --due-within 1

# --data and --file are mutually exclusive (must exit non-zero)
if "$JAVA" -jar "$JAR" --data tests/fixtures/bids.json --file tests/fixtures/bids.csv > /dev/null 2>&1; then
  echo "FAIL data-file-exclusive: expected non-zero exit"; fail=1
else
  echo "PASS data-file-exclusive"
fi

if [ "$fail" -ne 0 ]; then echo "TESTS FAILED"; exit 1; fi
echo "ALL TESTS PASSED"
