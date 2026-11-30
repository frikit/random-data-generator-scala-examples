/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

import io.github.frikit.rdg.munitsupport.RdgSuite
import io.github.frikit.rdg.scaladsl.*

/**
 * The ledger's invariants, checked after every one of 1,000 generated transfers between 40 generated accounts. Each
 * test has its own seed; a failure prints it with the commands that replay the same accounts and transfers.
 */
class LedgerPropertiesSuite extends munit.FunSuite with RdgSuite {

  /** One transfer: the ledger before it, the transfer, and its outcome. */
  private final case class Step(before: Ledger, transfer: Transfer, outcome: Either[Rejection, Ledger])

  /** A ledger of 40 generated accounts, the first frozen, and 1,000 generated transfers between them, in order. */
  private def run()(using Rdg): List[Step] = {
    // One account frozen for certain, so that every rule is reached for every seed (one in ten is frozen at random).
    val generated = rdgList[Account](40)(using LedgerFixtures.accounts)
    val ledger = Ledger.of(generated.head.copy(status = AccountStatus.Frozen) :: generated.tail)
    val transfers = rdgList[Transfer](1_000)(using LedgerFixtures.transfers(ledger))
    transfers
      .scanLeft(Option.empty[Step]) { (previous, transfer) =>
        val before = previous.fold(ledger)(step => step.outcome.getOrElse(step.before))
        Some(Step(before, transfer, before.transfer(transfer)))
      }
      .flatten
  }

  test("money is neither made nor lost: the total of every currency stays the same") {
    val steps = run()
    val totals = steps.head.before.totals
    steps.foreach(step => assertEquals(step.outcome.getOrElse(step.before).totals, totals, step.transfer))
  }

  test("no account ever goes below its overdraft limit") {
    run().flatMap(_.outcome.toOption).foreach(ledger => assert(ledger.accounts.values.forall(Ledger.isValid)))
  }

  test("an accepted transfer moves exactly its amount between its two accounts and touches no other") {
    for (case Step(before, transfer, Right(after)) <- run()) {
      assertEquals(after.accounts(transfer.from).balance, before.accounts(transfer.from).balance - transfer.amount)
      assertEquals(after.accounts(transfer.to).balance, before.accounts(transfer.to).balance + transfer.amount)
      assertEquals(
        after.accounts -- Seq(transfer.from, transfer.to),
        before.accounts -- Seq(transfer.from, transfer.to)
      )
    }
  }

  test("a refused transfer is refused for a reason that holds, and the generated mix reaches every rule") {
    val refused = run().collect { case Step(before, transfer, Left(rejection)) => (before, transfer, rejection) }

    refused.foreach { (before, transfer, rejection) =>
      val (from, to) = (before.accounts.get(transfer.from), before.accounts.get(transfer.to))
      val holds = rejection match {
        case Rejection.SameAccount => transfer.from == transfer.to
        case Rejection.UnknownAccount => from.isEmpty || to.isEmpty
        case Rejection.AccountFrozen => (from ++ to).exists(_.status == AccountStatus.Frozen)
        case Rejection.CurrencyMismatch => from.map(_.currency) != to.map(_.currency)
        case Rejection.InvalidAmount => transfer.amount <= 0
        case Rejection.InsufficientFunds => from.exists(a => a.balance - transfer.amount < -a.overdraftLimit)
      }
      assert(holds, s"$rejection for $transfer")
    }
    assertEquals(refused.map(_._3).toSet, Rejection.values.toSet)
  }

  test("applyAll gives the ledger of the steps one by one") {
    val steps = run()
    val (finalLedger, outcomes) = steps.head.before.applyAll(steps.map(_.transfer))
    assertEquals(finalLedger, steps.last.outcome.getOrElse(steps.last.before))
    assertEquals(outcomes.map(_.isRight), steps.map(_.outcome.isRight))
  }
}
