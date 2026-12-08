# random-data-generator-scala-examples

Showcases of the Scala side of the random-data-generator family: small but real projects that use
[random-data-generator-core](https://github.com/frikit/random-data-generator-core) and the Scala 3 modules of
[random-data-generator-scala](https://github.com/frikit/random-data-generator-scala) (`rdg[A]`, `rdgList`,
`rdgGenerator`, `Rdg` sessions, and the ScalaTest and MUnit `RdgSuite`) the way a team would. Each showcase is a
directory with its own build and a README that says what it shows and which API it uses; its tests are the
demonstration.

- **Documentation of the Scala API:** [frikit.github.io/random-data-generator-core/scala/](https://frikit.github.io/random-data-generator-core/scala/),
  and the limits of this version in the
  [README of random-data-generator-scala](https://github.com/frikit/random-data-generator-scala#limits-of-this-version)
- **Status:** nothing of the family is on Maven Central yet; the first release will be 0.1.0. Until then, the
  showcases build against pinned development builds (`0.1.0-dev.<commit>`) that the scripts below build from source
  and publish into `.rdg-local-repo/`, a Maven repository of this repository's own. Once the family is on Maven
  Central, the builds name the released versions and the install scripts go.

## Showcases

| Showcase | Build | What it shows | API |
| --- | --- | --- | --- |
| [http-service](http-service/) | sbt 1.13.1, Scala 3.3.9 | A lending library's HTTP service on http4s 0.23 with circe: its routes called in-process with requests generated in the test body; 100 valid books created and read back, every rule tried just past and at its bound, every broken field refused with a 400 that names it, loans that never lend more copies than the library holds; a pinned suite, and the replay of a failing test's data from its printed sbt command | `rdg[A]`, `rdgList`, `rdgGenerator`, `Rdg`, `Rdg.seeded`, `GeneratorConfig` field overrides, `RandomDataGenerator.streamConfig`, ScalaTest `RdgSuite` and `rdgSeed` |
| [domain-munit](domain-munit/) | Mill 1.4.0, Scala 3.3.9 | A bank ledger in plain Scala 3 (case classes with `Option`, `Set`, `Map`, `BigDecimal` and a JVM enum): what core builds for it unchanged, the overrides its invariants need, four invariants checked after each of 1,000 generated transfers, every transfer accepted exactly when the rules allow it, seeded sessions of one's own, and the replay of a failing test's data from its printed Mill command | `rdg[A]`, `rdgList`, `rdgGenerator(...).lazyList`, `Rdg.seeded`, `objectOverride`, `objectUniqueField`, MUnit `RdgSuite` and `rdgSeed` |

## Running

Needs JDK 21 or later (the showcases compile for Java 17), sbt and Mill on `PATH` (each build names its own
version: sbt 1.13.1 in `http-service/project/build.properties`, Mill 1.4.0 in the header of `domain-munit/build.mill`),
and the sibling checkouts `../random-data-generator-core` and `../random-data-generator-scala`, or network access to
clone them from GitHub.

```bash
export JAVA_HOME=/path/to/jdk-21
scripts/check.sh          # installs the pins, then checks, builds and tests every showcase from clean
```

One showcase at a time, once the pins are installed:

```bash
scripts/install_core.sh && scripts/install_scala.sh
(cd http-service && sbt test)
(cd domain-munit && mill ledger.test)
```

## The pins

[`rdg.properties`](rdg.properties) pins the development builds every showcase uses:

| Property | What it is |
| --- | --- |
| `coreRevision`, `coreVersion` | The commit of random-data-generator-core, and its version `0.1.0-dev.<first 12 characters>` |
| `rdgScalaRevision`, `rdgScalaVersion` | The commit of random-data-generator-scala (its `scala`, `scalatest` and `munit` modules), and their version; not the version of the Scala compiler |

- `scripts/install_core.sh` and `scripts/install_scala.sh` build those commits from a fresh clone, after checking
  that each is on its repository's `main`, and publish them into `.rdg-local-repo/` (git-ignored), recording the
  commit and each jar's SHA-256 beside the jar. They do nothing when the recorded jars are already there, and never
  write to `~/.m2` or `~/.ivy2/local`.
- The scala commit must pin the same core commit, because a showcase cannot take two versions of core:
  `install_scala.sh` refuses otherwise, and the pins move core first, then scala, then this repository.
- Each showcase names the versions in its own build, as a consumer project does. `scripts/verify_pins.sh` fails when
  one differs from the pins.
- Each build takes only the family from `.rdg-local-repo/` and everything else from Maven Central, and refuses a jar
  there whose record does not match.

## Repository layout

| Path | What it is |
| --- | --- |
| `http-service/` | The http4s showcase (sbt) |
| `domain-munit/` | The ledger showcase (Mill) |
| `scripts/` | `check.sh` (the gate), `install_core.sh`, `install_scala.sh`, `verify_pins.sh`, `require_java21.sh` |
| `rdg.properties` | The pins |

## License

MIT; see [LICENSE](LICENSE).
