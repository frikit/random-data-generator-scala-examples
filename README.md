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
- **Status:** the showcases build against the released 0.1.0 of random-data-generator-core and
  random-data-generator-scala from Maven Central.

## Showcases

| Showcase | Build | What it shows | API |
| --- | --- | --- | --- |
| [http-service](http-service/) | sbt 1.13.1, Scala 3.3.9 | A lending library's HTTP service on http4s 0.23 with circe: its routes called in-process with requests generated in the test body; 100 valid books created and read back, every rule tried just past and at its bound, every broken field refused with a 400 that names it, loans that never lend more copies than the library holds; a pinned suite, and the replay of a failing test's data from its printed sbt command | `rdg[A]`, `rdgList`, `rdgGenerator`, `Rdg`, `Rdg.seeded`, `GeneratorConfig` field overrides, `RandomDataGenerator.streamConfig`, ScalaTest `RdgSuite` and `rdgSeed` |
| [domain-munit](domain-munit/) | Mill 1.4.0, Scala 3.3.9 | A bank ledger in plain Scala 3 (case classes with `Option`, `Set`, `Map`, `BigDecimal` and a JVM enum): what core builds for it unchanged, the overrides its invariants need, four invariants checked after each of 1,000 generated transfers, every transfer accepted exactly when the rules allow it, seeded sessions of one's own, and the replay of a failing test's data from its printed Mill command | `rdg[A]`, `rdgList`, `rdgGenerator(...).lazyList`, `Rdg.seeded`, `objectOverride`, `objectUniqueField`, MUnit `RdgSuite` and `rdgSeed` |

## Running

Needs JDK 21 or later (the showcases compile for Java 17), sbt and Mill on `PATH` (each build names its own
version: sbt 1.13.1 in `http-service/project/build.properties`, Mill 1.4.0 in the header of `domain-munit/build.mill`),
and network access to Maven Central.

```bash
export JAVA_HOME=/path/to/jdk-21
scripts/check.sh          # checks the pins, then checks, builds and tests every showcase from clean
```

One showcase at a time:

```bash
(cd http-service && sbt test)
(cd domain-munit && mill ledger.test)
```

## The pins

[`rdg.properties`](rdg.properties) pins the versions every showcase uses:

| Property | What it is |
| --- | --- |
| `coreVersion` | The version of random-data-generator-core: `0.1.0`, from Maven Central |
| `rdgScalaVersion` | The version of random-data-generator-scala (its `scala`, `scalatest` and `munit` modules): `0.1.0`, from Maven Central; not the version of the Scala compiler |

- With released versions, `scripts/install_core.sh` and `scripts/install_scala.sh` do nothing. A development build
  (`<X.Y.Z>-dev.<first 12 characters>`, with `X.Y.Z` the next release and `coreRevision` or `rdgScalaRevision`
  naming its commit, for example `0.2.0-dev.<sha12>`) is built from a fresh clone, after checking that the commit is on its repository's `main`, and published into `.rdg-local-repo/`
  (git-ignored), with the commit and each jar's SHA-256 recorded beside the jar. The scripts never write to `~/.m2`
  or `~/.ivy2/local`.
- The scala version must be built against the same core, because a showcase cannot take two versions of core: the
  pins move core first, then scala, then this repository. For development builds, the scala commit must pin the same
  core commit; `install_scala.sh` refuses otherwise.
- Each showcase names the versions in its own build, as a consumer project does. `scripts/verify_pins.sh` fails when
  one differs from the pins.
- Each build resolves from `.rdg-local-repo/` and Maven Central only, never from Maven local or Ivy local, and refuses
  a development build in `.rdg-local-repo/` whose record does not match.

## Repository layout

| Path | What it is |
| --- | --- |
| `http-service/` | The http4s showcase (sbt) |
| `domain-munit/` | The ledger showcase (Mill) |
| `scripts/` | `check.sh` (the gate), `install_core.sh`, `install_scala.sh`, `verify_pins.sh`, `require_java21.sh` |
| `rdg.properties` | The pins |

## License

MIT; see [LICENSE](LICENSE).
