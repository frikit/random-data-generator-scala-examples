/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

import io.github.frikit.rdg.munitsupport.RdgSuite
import io.github.frikit.rdg.scaladsl.*
import org.junit.runner.notification.{Failure, RunListener, RunNotifier}

import java.io.{ByteArrayOutputStream, PrintStream}
import scala.collection.mutable.ListBuffer

/**
 * A failing test prints its seed and the commands that replay it. This suite runs an unpinned suite whose test fails
 * on the transfers it generated, as a test would on CI, reads the printed Mill command, and runs the suite again with
 * that seed the way the command passes it: the replay generates the same accounts and transfers.
 */
class ReplaySuite extends munit.FunSuite {

  private val MillReplay =
    """Replay with Mill: mill (\S+)\.testOnly '(\S+)' -- "([^"]+)" -Drdg\.munit\.seed=(-?\d+)""".r

  test("the printed Mill command replays the failing test with the same transfers") {
    val (first, printed) = run(None)
    assertEquals(first.failures, 1)
    val MillReplay(module, suite, selector, seed) = MillReplay.findFirstIn(printed).getOrElse(fail(printed)): @unchecked
    assertEquals(module, "ledger.test", "Mill runs this suite in the test module of ledger")
    assert(suite.startsWith(classOf[ReplaySuite].getName), suite)
    // MUnit selects by a glob over "<suite>.<test>"; the `$` of the anonymous suite's class name is a `*` in it.
    assertEquals(selector, s"${suite.replace('$', '*')}.a month of transfers ends with no frozen account touched")

    // -Drdg.munit.seed=<seed> after -- becomes this system property in the test JVM.
    val (replayed, _) = run(Some(seed))
    assertEquals(replayed.failures, 1)
    assertEquals(replayed.transfers, first.transfers)
  }

  /** An unpinned test that fails on its generated data; run only by this suite, so it is abstract. */
  abstract class MonthEndFixture extends munit.FunSuite with RdgSuite {
    val transfers = ListBuffer.empty[List[Transfer]]
    test("a month of transfers ends with no frozen account touched") {
      val ledger = Ledger.of(rdgList[Account](10)(using LedgerFixtures.accounts))
      val month = rdgList[Transfer](30)(using LedgerFixtures.transfers(ledger))
      transfers += month
      fail(s"simulated: the month-end report disagrees with ${month.head}")
    }
  }

  private final case class Outcome(transfers: List[List[Transfer]], failures: Int)

  private def run(seed: Option[String]): (Outcome, String) = {
    val suite = new MonthEndFixture {}
    var failures = 0
    val notifier = new RunNotifier
    notifier.addListener(new RunListener { override def testFailure(failure: Failure): Unit = failures += 1 })
    // System.err and the system property rdg.munit.seed belong to the whole JVM. Mill runs each test class in a worker
    // JVM of its own, one class at a time, so no other suite sees them; in a build that runs suites in parallel in one
    // JVM (sbt by default), run them one after the other.
    val buffer = new ByteArrayOutputStream()
    val original = System.err
    System.setErr(new PrintStream(buffer, true, "UTF-8"))
    seed.foreach(System.setProperty(RdgSuite.SeedSetting, _))
    try new munit.MUnitRunner(suite.getClass, suite).run(notifier)
    finally {
      System.setErr(original)
      System.clearProperty(RdgSuite.SeedSetting)
    }
    (Outcome(suite.transfers.toList, failures), buffer.toString("UTF-8"))
  }
}
