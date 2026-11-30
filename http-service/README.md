# http-service

The HTTP service of a lending library, on http4s 0.23 with circe: members borrow and return copies of the titles in
its catalogue. The routes check every request and answer with JSON; the tests call them in-process with hundreds of
requests that random-data-generator generates, and judge the answers by the service's own rules.

sbt 1.13.1, Scala 3.3.9, compiled for Java 17, built with JDK 21. It builds on its own:

```bash
../scripts/install_core.sh && ../scripts/install_scala.sh   # the pinned development builds, once
sbt test
sbt run                                                     # serves http://127.0.0.1:8080 until stopped
```

## The service

| Route | Answers |
| --- | --- |
| `POST /books` | 201 with the `Book`; 400 with the problems of an invalid `NewBook`, each naming its field; 409 for an ISBN the catalogue has |
| `GET /books`, `GET /books/<isbn>` | The catalogue, ordered by ISBN; one title, or 404 |
| `POST /loans` | 201 with the `Loan`; 400; 404 for an unknown ISBN; 409 when no copy is on the shelf |
| `POST /loans/<id>/return` | 200 with the returned `Loan`; 404; 409 when it is back already |

`Validation` holds the rules: an ISBN-13 with a correct check digit, a title and an author of 1 to 200 and 1 to 120
characters, a year from 1450 to this year, 1 to 50 copies, at most five subjects, a subtitle that is not blank, and
an email address for a loan. A body that is not the JSON of the request is a 400 too.

## What the tests show

| Test | Shows | API |
| --- | --- | --- |
| `LibraryRoutesTest` | 100 valid books created and read back one by one and as the catalogue, compared with the book the test writes out itself; 40 valid books with each of seven fields broken in turn, each refused with a 400 that names exactly that field; core's books without overrides refused for their ISBN; a duplicate ISBN refused with 409; a body that is not a book refused with 400; 150 loans over 20 titles checked against an independent count of the copies, then all returned; a loan of an unknown title | ScalaTest `RdgSuite`, `rdg[A]`, `rdgList[A](n)`, `Rdg(config)` from the test's session, `GeneratorConfig` field overrides |
| `SeededCatalogueTest` | A suite pinned with `rdgSeed`: the test's session has the pinned seed, a session of one's own with the same seed gives the same requests and the service the same responses, another seed gives other books, `rdg`, `rdgList` and `rdgGenerator` continue one stream, and a session handed to an `IO` with `using` generates there what the test body would | `rdgSeed`, `rdgSession`, `Rdg.seeded`, `rdgGenerator[A].take(n)` |
| `RulesAtTheirBoundsTest` | Each rule just past its bound and at it, on generated valid books, with the bounds written out rather than read from `Validation`: title, author, year, copies, subjects and each subject, subtitle, the ISBN prefix; the 404s of an unknown book and an unknown loan, a loan with an invalid ISBN, and the trimming of a stored book | `rdg[A]`, `rdgList[A](n)` |
| `ReplayTest` | Runs an unpinned suite whose test fails on the book it generated, reads the sbt command the failure printed, and runs the suite again with that seed as the command passes it: the replay generates the same book | `RdgSuite`'s failure report, `rdg.scalatest.seed` |

`LibraryFixtures` holds the fixtures: `books` and `loans` take the test's session with `using` and return a session of
their own, built from that session's configuration with a field override for each value core cannot know. Every
generator they add (`Generators.ofIsbn`, `ofCompanyCatchPhrase` for titles, `ofFullName` for authors, `ofInt` for
years and copies, `ofHobby` for subjects) draws from a named stream of that configuration
(`RandomDataGenerator.streamConfig`), so the test's seed decides all of them and replays them.

## Generate in the test body, run the route after

```scala
test("a second book with the same ISBN is refused with 409") {
  val client = TestClient()                                          // a new, empty library
  val List(first, second) = rdgList[NewBook](2)(using LibraryFixtures.books): @unchecked
  assert(client.post("/books", first)._1 == Status.Created)          // runs the route with unsafeRunSync()
  ...
}
```

The ScalaTest `RdgSuite` supports synchronous suites only, and keeps the test's session in a `DynamicVariable`, a
value bound to the test's thread. So every request body is generated in the test body, and only then does the test
run the route, synchronously, with `routes.orNotFound.run(request).unsafeRunSync()` (`TestClient`).

An `rdg[A]` inside an `IO` runs on cats-effect's threads, where the session is not the test's. A `DynamicVariable`
is inherited by the threads a test starts, so what that `rdg[A]` gets depends on when cats-effect started its threads:

- **In the suite whose test started them**, the threads keep that test's session: in that test the `IO` draws from
  the right session, and in the later tests of the suite it silently draws from that first test's session, so their
  seeds no longer replay what they generated.
- **In every other suite, or when cats-effect started before any test**, the threads have no session, and `rdg[A]`
  fails with `IllegalStateException` ("exists only while a test runs").
- **The MUnit `RdgSuite`** behaves the same for a test that returns a `Future`: its body may see the session of an
  earlier test.

When generation has to happen on another thread, hand the session over explicitly. Take it in the test body and pass
it with `using`:

```scala
test("generates inside an IO") {
  val session = rdgSession                                  // the test's session, read on the test's thread
  val book = IO(rdg[NewBook](using LibraryFixtures.books(using session))).unsafeRunSync()
  ...
}
```

A local `given Rdg = rdgSession` does not do this: an alias given is evaluated where it is first used, which is
inside the `IO`, on the other thread.

## What core does not give

- **Core knows nothing of ISBNs, titles or years.** Without the fixtures' overrides, `isbn`, `title` and `author` are
  random letters and `publishedYear` and `copies` any `Int`; `LibraryRoutesTest` shows the service refusing them. A
  field named `email` gets an email address by its name alone, so `NewLoan` needs no override for it.
- **`Option` is always a `Some` by default** (`objectOptionalEmptyProbability` is 0), with random text inside:
  `subtitle: Option[String]` is a random string. The rules accept any subtitle that is not blank, so the fixtures
  leave it to core.
- **`Generators.ofInt(min, max)` excludes `max`**: the fixtures pass `max + 1`.

## Running one test with a seed

A failing test prints its seed with commands that replay it, such as:

```bash
sbt 'testOnly io.github.frikit.rdg.examples.library.LibraryRoutesTest -- -z "a second book with the same ISBN is refused with 409" -Drdg.scalatest.seed=<the printed seed>'
```
