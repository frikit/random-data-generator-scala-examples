/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import io.github.frikit.rdg.scaladsl.*
import io.github.frikit.rdg.scalatest.RdgSuite
import org.http4s.Status
import org.scalatest.events.{Event, TestFailed}
import org.scalatest.funsuite.AnyFunSuite
import org.scalatest.{Args, ConfigMap, Reporter}

import java.io.{ByteArrayOutputStream, PrintStream}
import scala.collection.mutable.ListBuffer

/**
 * A failing test prints its seed and the commands that replay it. This test runs an unpinned suite whose test fails on
 * the book it generated, as a test would on CI, reads the printed sbt command, and runs the suite again with that seed
 * the way the command passes it: the replay generates the same book and fails the same way.
 */
class ReplayTest extends AnyFunSuite {

  private val SbtReplay = """Replay with sbt: sbt 'testOnly (\S+) -- -t "([^"]+)" -Drdg\.scalatest\.seed=(-?\d+)'""".r
  private val Pin = """Override rdgSeed with Some\((-?\d+)L\)""".r

  test("the printed sbt command replays the failing test with the same book") {
    val (first, printed) = run(Map.empty)
    assert(first.failed == 1)
    val SbtReplay(suite, test, seed) = SbtReplay.findFirstIn(printed).getOrElse(fail(printed)): @unchecked
    assert(suite.startsWith(classOf[ReplayTest].getName), suite)
    assert(test == "a reader borrows a new title")
    assert(Pin.findFirstMatchIn(printed).map(_.group(1)).contains(seed), "the report says how to pin the seed")

    // -Drdg.scalatest.seed=<seed> after -- reaches the suite as this config map entry.
    val (replayed, _) = run(Map("rdg.scalatest.seed" -> seed))
    assert(replayed.failed == 1)
    assert(replayed.books == first.books)
  }

  /** An unpinned test that fails on its generated data; run only by this test, so it is abstract. */
  abstract class BorrowingFixture extends AnyFunSuite with RdgSuite {
    val books = ListBuffer.empty[NewBook]
    test("a reader borrows a new title") {
      val client = TestClient()
      val book = rdg[NewBook](using LibraryFixtures.books)
      books += book
      assert(client.post("/books", book)._1 == Status.Created)
      fail(s"simulated: the reader could not borrow ${book.isbn} of ${book.publishedYear}")
    }
  }

  private final case class Outcome(books: List[NewBook], failed: Int)

  private def run(configMap: Map[String, Any]): (Outcome, String) = {
    val suite = new BorrowingFixture {}
    val events = ListBuffer.empty[Event]
    val reporter: Reporter = event => events += event
    val buffer = new ByteArrayOutputStream()
    val original = System.err
    System.setErr(new PrintStream(buffer, true, "UTF-8"))
    try suite.run(None, Args(reporter, configMap = ConfigMap(configMap.toSeq*)))
    finally System.setErr(original)
    (Outcome(suite.books.toList, events.count(_.isInstanceOf[TestFailed])), buffer.toString("UTF-8"))
  }
}
