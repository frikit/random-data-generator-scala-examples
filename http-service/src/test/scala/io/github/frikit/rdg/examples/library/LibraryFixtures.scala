/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import io.github.frikit.rdg.generator.{Generator, Generators, RandomDataGenerator}
import io.github.frikit.rdg.scaladsl.*

/**
 * The sessions that give the tests valid requests. Each takes the test's session with `using` and builds a session of
 * its own from that session's configuration, so it follows the test's seed: the same seed gives the same requests,
 * and a failing test's printed seed replays them. Every generator it adds draws from a named stream of that
 * configuration (`RandomDataGenerator.streamConfig`), so adding one does not shift the values of the others. Core's
 * `Generators.ofInt(min, max)` excludes `max`.
 */
object LibraryFixtures {

  /** The year the tests' service runs in, fixed so that no test depends on the clock. */
  val ThisYear = 2026

  // The bounds are written out, not read from Validation, so that a wrong constant there fails the tests.

  /** At most this many copies of a title, so that loans run out of copies. */
  val MaxCopies = 3

  /**
   * Valid `NewBook`s. Core knows nothing of ISBNs, titles or years: without these overrides `isbn`, `title` and
   * `author` are random letters and `publishedYear` and `copies` any `Int` (see `LibraryRoutesTest`).
   */
  def books(using session: Rdg): Rdg = {
    val streams = RandomDataGenerator.of(session.config)
    val subjectCount = Generators.ofInt(0, 5 + 1, streams.streamConfig("library.subject-count"))
    val subjects = Generators.ofHobby(streams.streamConfig("library.subject"))
    val subjectLists: Generator[List[String]] = () => List.fill(subjectCount.generate())(subjects.generate())
    Rdg(
      session.config.toBuilder
        .objectOverride(classOf[NewBook], "isbn", Generators.ofIsbn(streams.streamConfig("library.isbn")))
        .objectOverride(
          classOf[NewBook],
          "title",
          Generators.ofCompanyCatchPhrase(streams.streamConfig("library.title"))
        )
        .objectOverride(classOf[NewBook], "author", Generators.ofFullName(streams.streamConfig("library.author")))
        .objectOverride(
          classOf[NewBook],
          "publishedYear",
          Generators.ofInt(1450, ThisYear + 1, streams.streamConfig("library.year"))
        )
        .objectOverride(
          classOf[NewBook],
          "copies",
          Generators.ofInt(1, MaxCopies + 1, streams.streamConfig("library.copies"))
        )
        .objectOverride(classOf[NewBook], "subjects", subjectLists)
        .build()
    )
  }

  /**
   * `NewLoan`s for the titles `isbns`. The email address is core's: a field named `email` gets one by its name alone.
   */
  def loans(isbns: IndexedSeq[String])(using session: Rdg): Rdg = {
    val streams = RandomDataGenerator.of(session.config)
    val index = Generators.ofInt(0, isbns.size, streams.streamConfig("library.loan-isbn"))
    Rdg(session.config.toBuilder.objectOverride(classOf[NewLoan], "isbn", () => isbns(index.generate())).build())
  }
}
