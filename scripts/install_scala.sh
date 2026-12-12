#!/usr/bin/env bash
# A released rdgScalaVersion (rdg.properties) comes from Maven Central, and this script does nothing. A development
# build is built from its commit: this script installs the random-data-generator-scala modules (artifacts
# random-data-generator-scala_3, -scalatest_3 and -munit_3) at rdgScalaRevision as rdgScalaVersion,
# <X.Y.Z>-dev.<first 12 characters of rdgScalaRevision>, where X.Y.Z is scala's next release (its development line
# without -SNAPSHOT, for example 0.2.0-dev.<sha12>), into .rdg-local-repo/ at the repository root, where the
# showcases find them. It never writes to ~/.m2 or ~/.ivy2/local. It builds a fresh clone of that commit: the sibling
# checkout ${RDG_SCALA_DIR:-../random-data-generator-scala} when it has the commit, else GitHub. The checkout itself
# is never touched. The scala repository's own sbt build produces the jars.
#
# The modules depend on the core commit that the scala repository pins, and a showcase cannot take two core
# versions, so the scala commit must pin the same coreRevision as this repository: core moves first, then scala, then
# this repository. The clone's build gets this repository's core (scripts/install_core.sh), so core is built once.
#
# It records the commit and each jar's SHA-256 next to the jar, and installs again when either differs; both showcase
# builds refuse a module whose record does not match, so a jar installed some other way is never used.
#
# Usage: scripts/install_scala.sh        (does nothing when the installed jars already match)
#        RDG_SCALA_REINSTALL=1 scripts/install_scala.sh
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
property() {
  sed -n "s/^$1=//p" "$2"
}
scala_version="$(property rdgScalaVersion "$repo_root/rdg.properties")"
scala_revision="$(property rdgScalaRevision "$repo_root/rdg.properties")"
core_version="$(property coreVersion "$repo_root/rdg.properties")"
core_revision="$(property coreRevision "$repo_root/rdg.properties")"
modules=(scala scalatest munit)

if [[ "$scala_version" != *-dev.* ]]; then
  echo "rdgScalaVersion $scala_version is a release from Maven Central; nothing to install."
  exit 0
fi
if [[ ! "$scala_revision" =~ ^[0-9a-f]{40}$ ]]; then
  echo "rdgScalaRevision in rdg.properties must be a full 40-character commit SHA, not '$scala_revision'." >&2
  exit 1
fi
if [[ ! "$scala_version" =~ ^[0-9]+\.[0-9]+\.[0-9]+-dev\.${scala_revision:0:12}$ ]]; then
  echo "rdgScalaVersion $scala_version must be <X.Y.Z>-dev.${scala_revision:0:12}, named after rdgScalaRevision," \
    "with X.Y.Z scala's next release." >&2
  exit 1
fi

local_repo="$repo_root/.rdg-local-repo"
sha256() {
  shasum -a 256 "$1" | cut -d' ' -f1
}
module_dir() {
  echo "$1/io/github/frikit/random-data-generator-$2_3/${scala_version}"
}
module_jar() {
  echo "$(module_dir "$1" "$2")/random-data-generator-$2_3-${scala_version}.jar"
}
installed() {
  local module jar marker
  for module in "${modules[@]}"; do
    jar="$(module_jar "$local_repo" "$module")"
    marker="$(module_dir "$local_repo" "$module")/rdg-scala-revision.txt"
    [[ -f "$jar" && -f "$marker" && "$(cat "$marker")" == "$scala_revision $(sha256 "$jar")" ]] || return 1
  done
}

if [[ "${RDG_SCALA_REINSTALL:-}" != 1 ]] && installed; then
  echo "random-data-generator-scala $scala_version from $scala_revision is already in .rdg-local-repo."
  exit 0
fi

command -v sbt >/dev/null 2>&1 || {
  echo "sbt is not on PATH; the scala repository builds with it." >&2
  exit 1
}

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
scala_dir="${RDG_SCALA_DIR:-$repo_root/../random-data-generator-scala}"
if [[ -d "$scala_dir/.git" ]] && git -C "$scala_dir" cat-file -e "${scala_revision}^{commit}" 2>/dev/null; then
  echo "Building random-data-generator-scala $scala_revision from a clone of $scala_dir"
  git clone --quiet --no-checkout "$scala_dir" "$work/scala"
else
  echo "Building random-data-generator-scala $scala_revision from a clone of GitHub"
  git clone --quiet --no-checkout https://github.com/frikit/random-data-generator-scala.git "$work/scala"
fi
# A pin names a commit on scala's main, never a branch commit that a later force-push or branch deletion could lose.
if ! git -C "$work/scala" merge-base --is-ancestor "$scala_revision" origin/main; then
  echo "rdgScalaRevision $scala_revision is not on the main branch of random-data-generator-scala." >&2
  exit 1
fi
git -C "$work/scala" -c advice.detachedHead=false checkout --quiet "$scala_revision"

# Both the core version and, when core is a development build, the core commit must match. A released core has no
# coreRevision in either repository, and the version alone names it.
scala_core_version="$(property coreVersion "$work/scala/rdg.properties")"
scala_core_revision="$(property coreRevision "$work/scala/rdg.properties")"
if [[ "$scala_core_version" != "$core_version" || "$scala_core_revision" != "$core_revision" ]]; then
  echo "random-data-generator-scala $scala_revision pins core $scala_core_version ($scala_core_revision), and this" >&2
  echo "repository pins $core_version ($core_revision): move both to the same core (core first, then scala, then" >&2
  echo "this repository)." >&2
  exit 1
fi

# The clone's build loads only with the pinned core and its record in the clone's own .rdg-local-repo; it gets the
# one that install_core.sh built and recorded for this repository.
"$repo_root/scripts/install_core.sh"
core_path="io/github/frikit/random-data-generator-core/${core_version}"
mkdir -p "$work/scala/.rdg-local-repo/$(dirname "$core_path")"
cp -R "$local_repo/$core_path" "$work/scala/.rdg-local-repo/$core_path"

# The scala build takes its version from rdg.properties (a snapshot) and publishes only into its own .rdg-local-repo;
# the version is set to the fixed development version for this one run.
(cd "$work/scala" && sbt -batch "set ThisBuild / version := \"$scala_version\"" publish)

for module in "${modules[@]}"; do
  published="$(module_dir "$work/scala/.rdg-local-repo" "$module")"
  test -f "$(module_jar "$work/scala/.rdg-local-repo" "$module")" || {
    echo "The scala repository's publish left no $(module_jar "$work/scala/.rdg-local-repo" "$module")." >&2
    exit 1
  }
  # The published POM must name the pinned core and, for the test integrations, the scala module of this version.
  pom="$published/random-data-generator-${module}_3-${scala_version}.pom"
  grep -q "<version>${scala_version}</version>" "$pom" || {
    echo "$pom does not name version $scala_version." >&2
    exit 1
  }
  if [[ "$module" == scala ]]; then
    grep -q "<version>${core_version}</version>" "$pom" || {
      echo "$pom does not depend on random-data-generator-core $core_version." >&2
      exit 1
    }
  fi
  rm -rf "$(module_dir "$local_repo" "$module")"
  mkdir -p "$(dirname "$(module_dir "$local_repo" "$module")")"
  cp -R "$published" "$(module_dir "$local_repo" "$module")"
  jar="$(module_jar "$local_repo" "$module")"
  echo "$scala_revision $(sha256 "$jar")" >"$(module_dir "$local_repo" "$module")/rdg-scala-revision.txt"
done
echo "Installed random-data-generator-scala $scala_version from $scala_revision into .rdg-local-repo."
