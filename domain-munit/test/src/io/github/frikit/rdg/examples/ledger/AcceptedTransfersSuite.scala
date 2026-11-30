/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

import io.github.frikit.rdg.munitsupport.RdgSuite
import io.github.frikit.rdg.scaladsl.*

/**
 * The bank's rules written again here, without the ledger: every one of 1,000 generated transfers must be accepted
 * exactly when they allow it. Three cases that generated data almost never reaches are written out.
 */
class AcceptedTransfersSuite extends munit.FunSuite with RdgSuite {

  /** Whether the bank's rules allow `transfer` on `ledger`. */
  private def allowed(ledger: Ledger, transfer: Transfer): Boolean =
    (ledger.accounts.get(transfer.from), ledger.accounts.get(transfer.to)) match {
      case (Some(from), Some(to)) =>
        from.iban != to.iban &&
        from.status == AccountStatus.Open && to.status == AccountStatus.Open &&
        from.currency == to.currency &&
        transfer.amount > 0 && transfer.amount.bigDecimal.stripTrailingZeros.scale <= 2 &&
        from.balance - transfer.amount >= -from.overdraftLimit
      case _ => false
    }

  test("a transfer is accepted exactly when the rules allow it") {
    val generated = rdgList[Account](40)(using LedgerFixtures.accounts)
    var ledger = Ledger.of(generated.head.copy(status = AccountStatus.Frozen) :: generated.tail)
    rdgList[Transfer](1_000)(using LedgerFixtures.transfers(ledger)).foreach { transfer =>
      val outcome = ledger.transfer(transfer)
      assertEquals(outcome.isRight, allowed(ledger, transfer), transfer)
      ledger = outcome.getOrElse(ledger)
    }
  }

  test("the bounds: an amount of zero, a third decimal, and exactly the overdraft limit") {
    val List(first, second) = rdgList[Account](2)(using LedgerFixtures.accounts): @unchecked
    val from = first.copy(
      status = AccountStatus.Open,
      currency = "EUR",
      balance = BigDecimal("10.00"),
      overdraftLimit = BigDecimal(100)
    )
    val to = second.copy(status = AccountStatus.Open, currency = "EUR")
    val ledger = Ledger.of(Seq(from, to))
    def outcome(amount: String): Either[Rejection, Ledger] =
      ledger.transfer(Transfer(from.iban, to.iban, BigDecimal(amount), None))

    assertEquals(outcome("0").left.toOption, Some(Rejection.InvalidAmount))
    assertEquals(outcome("0.001").left.toOption, Some(Rejection.InvalidAmount))
    assert(outcome("110.00").isRight, "down to exactly the overdraft limit")
    assertEquals(outcome("110.01").left.toOption, Some(Rejection.InsufficientFunds))
  }
}
