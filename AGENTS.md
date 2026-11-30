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
   only places that talk to agents.
2. **Conventional Commits**, one logical change per commit, factual messages with no trailers (`feat(http-service):`,
   `fix(domain-munit):`, `build(deps):`, `docs:`, `chore:`). Never change the git identity (`git config user.*`).
3. **Run `scripts/check.sh` before every commit.** It installs the pinned builds, checks that every showcase names
   them and that every Scala file has the license header, and builds and tests every showcase from clean,
   formatting included.
4. **Never weaken a test to make it pass.** A showcase's tests are its demonstration: never lower a count, drop a
   check, skip a test, or assert less than before. When a value the family generates changes, find out why.
5. **jqwik is not used.** No jqwik module, and no library that depends on it.
6. **Scala 3.3 (the LTS line) for Java 17.** Showcases compile with Scala 3.3.9 and `-release 17` and build with
   JDK 21.
7. **The family comes only from `.rdg-local-repo/`**, which only the install scripts write; everything else comes
   from Maven Central. Never resolve the family from Maven local or Ivy local, never write to `~/.m2` or
   `~/.ivy2/local`, and never change the user's global sbt or Mill configuration.
8. **No CI, no GitHub workflow, no Dependabot**, unless the owner asks for one.
9. **Ask before you:** add or remove a showcase, add a dependency or upgrade one, move the pins, or change what a
   showcase demonstrates. Stop and report instead of guessing.
10. **Work on a branch and open a pull request.** Never push to `main` directly, and never force-push a shared branch.

## Repository layout

| Path | What it is |
| --- | --- |
| `http-service/` | sbt showcase: a lending library's HTTP service on http4s; `LibraryFixtures` holds its fixtures |
| `domain-munit/` | Mill showcase: a bank ledger in plain Scala 3; `LedgerFixtures` holds its fixtures |
| `scripts/check.sh` | The gate |
| `scripts/install_core.sh`, `scripts/install_scala.sh` | Build the pinned commits and publish them into `.rdg-local-repo/` |
| `scripts/verify_pins.sh` | Fails when a showcase's build names other versions than the pins |
| `rdg.properties` | The pins: `coreRevision`, `coreVersion`, `rdgScalaRevision`, `rdgScalaVersion` |
| `.rdg-local-repo/` | The repository's own Maven repository (git-ignored) |

## Commands

```bash
export JAVA_HOME=/path/to/jdk-21
scripts/check.sh                                          # the gate; required before every commit
scripts/install_core.sh && scripts/install_scala.sh       # the pinned builds, once
(cd http-service && sbt --no-global test)                 # one sbt showcase
(cd http-service && sbt --no-global scalafmtAll scalafmtSbt)   # format it
(cd domain-munit && mill ledger.test)                     # the Mill showcase
(cd domain-munit && mill ledger.reformat + ledger.test.reformat)   # format it
```

A failing test prints its seed with an sbt and a Mill command that replay it; run the one for the showcase's build
tool from the showcase's directory.

## How to work

- **Reading the API.** Use the family's documentation, the README of random-data-generator-scala (its "Limits of
  this version") and the public API of the pinned commits, not memory. Where the library does not do what a showcase
  needs, say so in the showcase's README and handle it in the open (an override, a fixture), never by hiding it.
- **Sessions.** Generate in the test body, on the test's thread: `RdgSuite` keeps the test's session in a
  `DynamicVariable`, which code on other threads (an `IO`, a `Future`) does not reliably see. A fixture takes the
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
- **Moving the pins:** change `coreRevision` and `coreVersion` (`1.0.0-dev.<first 12 characters>`), or
  `rdgScalaRevision` and `rdgScalaVersion`, together, in `rdg.properties` and in every showcase's build; the scala
  commit must pin the same core commit. Both commits must be on their repository's `main`.
- **Seeds.** Tests that are not pinned run with a new seed each time. A test must pass for every seed; if it fails,
  replay the printed seed and fix the cause.

## Definition of done

- [ ] `scripts/check.sh` passes and prints `All checks passed.`
- [ ] Every new test exercises the API its showcase's README names, with assertions on generated data.
- [ ] The README of each changed showcase, and the root README, say what changed.
- [ ] No new dependency without the owner's agreement; every version is the latest stable on Maven Central when added.
- [ ] Commit messages and the pull request follow rules 1 and 2.
