#!/usr/bin/env bash
# The gate: run it before every commit. It checks the names the docs give (scripts/verify_contributor_docs.py),
# installs the pinned random-data-generator builds into .rdg-local-repo/, checks that every showcase names them,
# checks the license header of every Scala file, and builds every showcase from clean: formatting (scalafmt with the
# .scalafmt.conf of each showcase), compilation and tests. Any failure stops it.
#
# Usage: scripts/check.sh
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

step() {
  echo
  echo "==> $*"
}
fail() {
  echo "check failed: $*" >&2
  exit 1
}

scripts/require_java21.sh
# Every name the docs give (paths, classes, commands, links) still exists, and llms.txt indexes every
# document. It takes a moment, so it runs before the builds.
python3 -I scripts/verify_contributor_docs.py . || fail "the docs name something that does not exist"
command -v sbt >/dev/null 2>&1 || fail "sbt is not on PATH; http-service and scripts/install_scala.sh build with it."
command -v mill >/dev/null 2>&1 || fail "mill is not on PATH; domain-munit builds with it."

step "Install the pinned random-data-generator builds into .rdg-local-repo"
scripts/install_core.sh
scripts/install_scala.sh
scripts/verify_pins.sh || fail "a showcase names other versions than rdg.properties"

step "License headers and scalafmt configuration"
header_lines="$(wc -l <LICENSE_HEADER | tr -d ' ')"
missing=()
while IFS= read -r file; do
  head -n "$header_lines" "$file" | cmp -s - LICENSE_HEADER || missing+=("$file")
done < <(git ls-files --cached --others --exclude-standard -- '*.scala')
[[ ${#missing[@]} -eq 0 ]] || fail "these Scala files do not start with LICENSE_HEADER: ${missing[*]}"
cmp -s http-service/.scalafmt.conf domain-munit/.scalafmt.conf ||
  fail "http-service/.scalafmt.conf and domain-munit/.scalafmt.conf differ; keep them the same"
echo "Every Scala file starts with LICENSE_HEADER, and the showcases share one scalafmt configuration."

# --no-global: the user's global sbt plugins and settings (~/.sbt/1.0) take no part in the build.
step "http-service (sbt)"
(cd http-service && sbt --no-global -batch clean scalafmtCheckAll scalafmtSbtCheck test) ||
  fail "http-service (see above)"

step "domain-munit (Mill)"
(cd domain-munit && mill --no-daemon clean && mill --no-daemon ledger.checkFormat + ledger.test.checkFormat + ledger.test) ||
  fail "domain-munit (see above)"

echo
echo "All checks passed."
