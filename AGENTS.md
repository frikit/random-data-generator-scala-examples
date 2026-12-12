# Guide for AI coding agents

This file is for AI coding agents that change random-data-generator-scala-examples. Read it before your first edit.

This repository holds showcases of the Scala side of the random-data-generator family: small but real projects, each
in its own directory with its own build, whose tests show how a team uses
[random-data-generator-core](https://github.com/frikit/random-data-generator-core) and the modules of
[random-data-generator-scala](https://github.com/frikit/random-data-generator-scala). The owner runs it by hand;
there is no CI. Its readers rely on one promise above all: **every showcase builds and its tests really exercise the
API its README names**, so what a reader copies from it works.

## Rules that are never negotiable

1. **No AI attribution, anywhere.** No `Co-Authored-By` trailer, no "Generated with" line, and no mention of Claude,
   Codex, Copilot, ChatGPT or any other AI tool, or of an AI having written or reviewed the change, in commit
   messages, branch names, pull request titles or bodies, code, comments or docs. This file and `CLAUDE.md` are the
   only places that talk to agents; `llms.txt` is an index of the docs and says nothing else.
2. **Conventional Commits**, one logical change per commit, factual messages with no trailers (`feat(http-service):`,
   `fix(domain-munit):`, `build(deps):`, `docs:`, `chore:`). Never change the git identity (`git config user.*`).
3. **Run `scripts/check.sh` before every commit.** It checks the names the docs give, installs the pinned builds, checks that every showcase names
   them and that every Scala file has the license header, and builds and tests every showcase from clean,
   formatting included.
4. **Never weaken a test to make it pass.** A showcase's tests are its demonstration: never lower a count, drop a
   check, skip a test, or assert less than before. When a value the family generates changes, find out why.
5. **jqwik is not used.** No jqwik module, and no library that depends on it.
6. **Scala 3.3 (the LTS line) for Java 17.** Showcases compile with Scala 3.3.9 and `-release 17` and build with
   JDK 21.
7. **The family comes only from Maven Central or `.rdg-local-repo/`**: a release from Maven Central, a development
   build from `.rdg-local-repo/`, which only the install scripts write; everything else comes from Maven Central.
   Never resolve the family from Maven local or Ivy local, never write to `~/.m2` or `~/.ivy2/local`, and never
   change the user's global sbt or Mill configuration.
8. **No CI, no GitHub workflow, no Dependabot**, unless the owner asks for one.
9. **Ask before you:** add or remove a showcase, add a dependency or upgrade one, move the pins, or change what a
   showcase demonstrates, or merge a pull request. Stop and report
   instead of guessing.
10. **Work on a branch and open a pull request.** Never push to `main` directly, and never force-push a shared branch.

## Start here

| You want to | Read |
| --- | --- |
| Know what the showcases are and how to build them | [README.md](README.md) |
| Understand a showcase before changing it | Its README: [http-service](http-service/README.md) |
| Understand a showcase before changing it | Its README: [domain-munit](domain-munit/README.md) |
| Write a test in an existing showcase | Its README's test table, then [How to work](#how-to-work) |
| Add a showcase, or move the pins | [How to work](#how-to-work) |
| Upgrade a dependency | [How to work](#how-to-work), after the owner agrees (rule on asking) |
| Look up the family's API | The [Scala page](https://frikit.github.io/random-data-generator-core/scala/) of the documentation site |
| Find any other document | [llms.txt](llms.txt), the index of every document in the repository |

## Before the first command

- **A JDK 21 or later** as `JAVA_HOME` (on macOS, `/usr/libexec/java_home -v 21`); the code targets Java 17.
- **On `PATH`:** `git`, `python3` (the documentation check), and the `sbt` runner and `mill` (`scripts/check.sh`
  stops without them).
- **Network:** Maven Central; GitHub when a development build is pinned and a sibling checkout lacks its commit.
- **The pinned builds:** the pins are the released 0.1.0 of core and scala, from Maven Central, and the install
  scripts do nothing. For a development build (`0.2.0-dev.<sha12>` with `coreRevision` or `rdgScalaRevision`),
  `scripts/install_core.sh` and `scripts/install_scala.sh` build core at `coreRevision` and scala at
  `rdgScalaRevision` from the sibling checkouts `../random-data-generator-core` and `../random-data-generator-scala` (or
  `RDG_CORE_DIR`, `RDG_SCALA_DIR`) when they have those commits, else from GitHub, and never touch the checkouts.
  `RDG_CORE_REINSTALL=1` and `RDG_SCALA_REINSTALL=1` build them again.
- **Inside and outside the repository:** the install scripts write the family's builds to `.rdg-local-repo/` in this
  checkout, not to `~/.m2`; sbt, Mill and coursier keep their caches in your home directory. Never run two copies of
  `scripts/check.sh` at once.
- **How long:** `scripts/check.sh` a few minutes once the pinned builds are installed; installing them the first
  time a few more.

## Repository layout

| Path | What it is |
| --- | --- |
| `http-service/` | sbt showcase: a lending library's HTTP service on http4s; `LibraryFixtures` holds its fixtures |
| `domain-munit/` | Mill showcase: a bank ledger in plain Scala 3; `LedgerFixtures` holds its fixtures |
| `scripts/check.sh` | The gate |
| `scripts/verify_contributor_docs.py`, `scripts/contributor-docs-allowlist.txt` | The docs check that `scripts/check.sh` runs first, and its exceptions |
| `scripts/install_core.sh`, `scripts/install_scala.sh` | Build a pinned development build's commits and publish them into `.rdg-local-repo/`; nothing for a release |
| `scripts/verify_pins.sh` | Fails when a showcase's build names other versions than the pins |
| `rdg.properties` | The pins: `coreVersion` and `rdgScalaVersion` (with `coreRevision` and `rdgScalaRevision` for a development build) |
| `.rdg-local-repo/` | The repository's own Maven repository (git-ignored) |

## Commands

```bash
export JAVA_HOME=/path/to/jdk-21
scripts/check.sh                                          # the gate; required before every commit
scripts/install_core.sh && scripts/install_scala.sh       # a pinned development build, once
(cd http-service && sbt --no-global test)                 # one sbt showcase
(cd http-service && sbt --no-global scalafmtAll scalafmtSbt)   # format it
(cd domain-munit && mill ledger.test)                     # the Mill showcase
(cd domain-munit && mill ledger.reformat + ledger.test.reformat)   # format it
```

A failing test prints its seed with an sbt and a Mill command that replay it; run the one for the showcase's build
tool from the showcase's directory.

## How to work

- **Reading the API.** Use the family's documentation, the README of random-data-generator-scala (its "Limits of
  this version") and the public API of the pinned versions, not memory. Where the library does not do what a showcase
  needs, say so in the showcase's README and handle it in the open (an override, a fixture), never by hiding it.
- **Sessions.** Generate in the test body, on the test's thread: `RdgSuite` keeps the test's session on that thread
  only, and on other threads (an `IO`, a `Future`) `rdgSession` fails. A fixture takes the
  test's session with `using` and builds its own from `session.config`, with every added generator seeded from a
  named stream (`RandomDataGenerator.streamConfig`), so the test's seed replays it.
- **Adding a showcase** (after the owner agrees):
  1. A new directory with its own build that works on its own, resolving the family from `../.rdg-local-repo` and
     everything else from Maven Central, and refusing a jar without the install scripts' record (as
     `http-service/project/RdgLocalRepository.scala` and `domain-munit/build.mill` do).
  2. The family's versions as `val rdgCoreVersion` and `val rdgScalaVersion` in the build, equal to the pins; add the
     build file to `scripts/verify_pins.sh`.
  3. A copy of the shared `.scalafmt.conf`, the license header on every Scala file, and a step in
     `scripts/check.sh`.
  4. A `README.md`: what the project is, what each test shows, which API it uses, and what the library does not do
     for it.
  5. Tests that generate many objects and judge them with something independent of the library (the service, an
     invariant, a recount), plus at least one that shows the check refuses bad data.
  6. A row in the README's showcase table and in the layout table here.
- **Moving the pins:** change `coreVersion` and `rdgScalaVersion` in `rdg.properties` and in every showcase's build;
  the scala version must be built against the same core. For a development build, set `coreRevision` and
  `coreVersion` (`<X.Y.Z>-dev.<first 12 characters>`, with `X.Y.Z` the next release of core), or `rdgScalaRevision`
  and `rdgScalaVersion` (the same, with the next release of scala), together; the scala commit must pin the same core
  commit, and both commits must be on their repository's `main`. Then reread what `AGENTS.md` and the READMEs say
  about the library's behaviour: a new pin can make a sentence untrue.
- **Upgrading a dependency** (after the owner agrees): change its version in the showcase's build
  (`http-service/build.sbt` and `http-service/project/plugins.sbt`, `domain-munit/build.mill`) to the latest stable
  release on Maven Central, run `scripts/check.sh`, and say in the showcase's README if what it shows changes.
- **Seeds.** Tests that are not pinned run with a new seed each time. A test must pass for every seed; if it fails,
  replay the printed seed and fix the cause.

## Definition of done

- [ ] `scripts/check.sh` passes and prints `All checks passed.`
- [ ] Every new test exercises the API its showcase's README names, with assertions on generated data.
- [ ] The README of each changed showcase, and the root README, say what changed.
- [ ] No new dependency without the owner's agreement; every version is the latest stable on Maven Central when added.
- [ ] Commit messages and the pull request follow rules 1 and 2.

## The family

Eight repositories under [github.com/frikit](https://github.com/frikit), checked out side by side (`../<name>`) when they work together:

| Repository | What it holds | Builds against |
| --- | --- | --- |
| [random-data-generator-core](https://github.com/frikit/random-data-generator-core) | Generators, configuration, seeding, locale data, object generation, and the documentation site | nothing of the family |
| [random-data-generator-java](https://github.com/frikit/random-data-generator-java) | JUnit extension, Jackson 3 module, Spring Boot starter | core |
| [random-data-generator-kotlin](https://github.com/frikit/random-data-generator-kotlin) | Kotlin DSL, Kotest extensions | core, java |
| [random-data-generator-scala](https://github.com/frikit/random-data-generator-scala) | Scala 3 API, ScalaTest and MUnit integrations | core |
| [random-data-generator-benchmarks](https://github.com/frikit/random-data-generator-benchmarks) | JMH comparison with other libraries, run locally | core |
| [random-data-generator-java-examples](https://github.com/frikit/random-data-generator-java-examples) | Showcase projects in Java | core, java |
| [random-data-generator-kotlin-examples](https://github.com/frikit/random-data-generator-kotlin-examples) | Showcase projects in Kotlin | core, kotlin |
| [random-data-generator-scala-examples](https://github.com/frikit/random-data-generator-scala-examples) | Showcase projects in Scala | core, scala |

Every repository that builds against another one uses a released version of it from Maven Central. When it needs a
merged change that is not released yet, it pins that commit as a development build instead, which the install scripts
build: `<X.Y.Z>-dev.<sha12>`, where `X.Y.Z` is the next release of the pinned repository (its development line without
`-SNAPSHOT`), for example `0.2.0-dev.<sha12>`. A change that crosses repositories lands in this order:
core first, then each repository moves its pin to the merged commit (java before kotlin), the benchmarks and
`-examples` repositories last. The user guides of every module are on the [documentation site](https://frikit.github.io/random-data-generator-core/).

## When you are stuck

- `scripts/check.sh` fails in a showcase after the pins moved: read what the new commits changed (their changelogs)
  before you touch a test; a test that asserts less is never the fix (rule 4).
- A test fails for one seed only: `RdgSuite` printed the seed and the sbt and Mill commands that replay it; run
  one and fix the cause. Never pin another seed to make it pass.
- An install script says a pin is not on its repository's main branch, or that the two pins name different core
  commits: the pins must name merged commits, and the language commit must pin the same core as this repository.
- `scripts/verify_pins.sh` says a build names other versions than the pins: set the build's versions to the pins.
- You need a decision (a showcase, a dependency, what to demonstrate): stop, write down the options with evidence,
  and ask. Do not pick one silently.
