#!/usr/bin/env bash
# Fails when a showcase's build names other random-data-generator versions than the pins in rdg.properties. Each
# showcase names its versions in its own build, as a consumer project does, in two vals (rdgCoreVersion and
# rdgScalaVersion) that every line naming a module of the family uses; this keeps them on the pins that the install
# scripts build.
#
# Usage: scripts/verify_pins.sh
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
property() {
  sed -n "s/^$1=//p" "$repo_root/rdg.properties"
}
# The value of `val <name> = "<value>"` in a build file (build.sbt or build.mill).
build_value() {
  sed -n "s/^ *val $1 = \"\(.*\)\"$/\1/p" "$repo_root/$2"
}
core_version="$(property coreVersion)"
scala_version="$(property rdgScalaVersion)"
failures=0

expect() {
  local where="$1" name="$2" expected="$3" actual
  actual="$(build_value "$name" "$where")"
  if [[ "$actual" != "$expected" ]]; then
    echo "$where: $name is '$actual', but rdg.properties pins $expected." >&2
    failures=$((failures + 1))
  fi
}

for build in http-service/build.sbt domain-munit/build.mill; do
  expect "$build" rdgCoreVersion "$core_version"
  expect "$build" rdgScalaVersion "$scala_version"

  # Every line that names a module of the family uses those two vals: rdgCoreVersion for core, rdgScalaVersion for
  # the scala, scalatest and munit modules. No other line spells a development version out.
  while IFS= read -r line; do
    case "$line" in
      *random-data-generator-core*rdgCoreVersion*) ;;
      *random-data-generator-scala*rdgScalaVersion* | *random-data-generator-scalatest*rdgScalaVersion* | \
        *random-data-generator-munit*rdgScalaVersion*) ;;
      *)
        echo "$build names a random-data-generator module without its pin val: $line" >&2
        failures=$((failures + 1))
        ;;
    esac
  done < <(grep -E 'random-data-generator-(core|scala|scalatest|munit)' "$repo_root/$build" || true)
  if grep -nE '[0-9]+\.[0-9]+\.[0-9]+-dev\.' "$repo_root/$build" | grep -vE '^[0-9]+: *val rdg(Core|Scala)Version = ' >&2; then
    echo "$build spells a development version out beside the two pin vals; use rdgCoreVersion or rdgScalaVersion." >&2
    failures=$((failures + 1))
  fi
done

if [[ $failures -gt 0 ]]; then
  exit 1
fi
echo "Every showcase names core $core_version and random-data-generator-scala $scala_version."
