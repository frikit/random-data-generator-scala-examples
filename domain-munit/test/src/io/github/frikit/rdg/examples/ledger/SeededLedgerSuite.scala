/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

import io.github.frikit.rdg.munitsupport.RdgSuite
import io.github.frikit.rdg.scaladsl.*

/** Seeded sessions of one's own with `Rdg.seeded`, and a suite pinned with `rdgSeed`. */
class SeededLedgerSuite extends munit.FunSuite with RdgSuite {

  private val Pinned = 20261130L

  override protected def rdgSeed: Option[Long] = Some(Pinned)

  /** The final balances of 20 accounts after 200 transfers, all generated from `session`. */
  private def finalBalances(using session: Rdg): Map[String, BigDecimal] = {
    val ledger = Ledger.of(rdgList[Account](20)(using LedgerFixtures.accounts))
    val (after, _) = ledger.applyAll(rdgList[Transfer](200)(using LedgerFixtures.transfers(ledger)))
    after.accounts.view.mapValues(_.balance).toMap
  }

  test("the pin of the suite seeds the session of each test") {
    assertEquals(rdgSession.config.getSeed.getAsLong, Pinned)
  }

  test("the same seed gives the same accounts, transfers and final balances") {
    assertEquals(finalBalances, finalBalances(using Rdg.seeded(Pinned)))
    assertEquals(finalBalances(using Rdg.seeded("ledger")), finalBalances(using Rdg.seeded("ledger")))
  }

  test("another seed gives another ledger") {
    assertNotEquals(finalBalances(using Rdg.seeded(1L)).keySet, finalBalances(using Rdg.seeded(2L)).keySet)
  }

  test("rdgGenerator continues the stream of the session, lazily") {
    given Rdg = LedgerFixtures.accounts(using rdgSession)
    val first = rdg[Account]
    // Accounts up to the first frozen one, however many that takes: each is generated when the list reaches it.
    val untilFrozen = rdgGenerator[Account].lazyList.takeWhile(_.status == AccountStatus.Open).toList
    val all = first :: untilFrozen
    assertEquals(all, rdgList[Account](all.size)(using LedgerFixtures.accounts(using Rdg.seeded(Pinned))))
  }
}
