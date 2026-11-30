/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

import io.github.frikit.rdg.munitsupport.RdgSuite
import io.github.frikit.rdg.scaladsl.*

/** What core builds for the domain's case classes, with and without the fixtures' overrides. */
class AccountGenerationSuite extends munit.FunSuite with RdgSuite {

  test("core builds the case classes: a nested case class, Option, Set, Map, BigDecimal and a JVM enum") {
    val accounts = rdgList[Account](200)

    accounts.foreach { account =>
      assert(account.owner.email.contains("@"), "a field named email gets an email address")
      assert(account.owner.firstName.nonEmpty && account.owner.lastName.nonEmpty)
      assert(account.tags.isInstanceOf[Set[?]] && account.limits.isInstanceOf[Map[?, ?]])
      assert(account.limits.values.forall(_.isInstanceOf[BigDecimal]), "Scala BigDecimal, inside a Map too")
    }
    assert(accounts.forall(_.status.isInstanceOf[AccountStatus]))
    assert(
      accounts.forall(account => account.nickname.isDefined && account.owner.phone.isDefined),
      "objectOptionalEmptyProbability is 0 by default: every Option is a Some"
    )
    val sometimesEmpty =
      rdgList[Account](200)(using Rdg(rdgSession.config.toBuilder.objectOptionalEmptyProbability(0.3).build()))
    assert(sometimesEmpty.exists(_.nickname.isEmpty) && sometimesEmpty.exists(_.nickname.isDefined))
  }

  test("the balances from core are already valid amounts, but in one currency, in the millions, and never frozen") {
    val accounts = rdgList[Account](200)

    assert(accounts.forall(Ledger.isValid))
    assertEquals(
      accounts.map(_.currency).distinct.size,
      1,
      "the currency of the configuration's locale, Locale.US unless set"
    )
    assertEquals(
      accounts.map(_.status).toSet,
      Set(AccountStatus.Open),
      "under a field named status core keeps only the constants it knows as lifecycle names: Open is one, Frozen is not"
    )
    assert(accounts.map(_.balance).max > BigDecimal(100_000))
  }

  test("the overrides of the fixtures give the accounts the tests need, and keep the rules of the bank") {
    val accounts = rdgList[Account](500)(using LedgerFixtures.accounts)

    assert(accounts.forall(Ledger.isValid))
    assertEquals(accounts.map(_.iban).distinct.size, accounts.size, "objectUniqueField(\"iban\")")
    assertEquals(accounts.map(_.currency).toSet, LedgerFixtures.Currencies.toSet)
    assert(accounts.forall(_.balance <= BigDecimal(5_000)))
    assert(accounts.exists(_.status == AccountStatus.Frozen) && accounts.exists(_.status == AccountStatus.Open))
    assert(accounts.forall(account => account.owner.email.contains("@")), "the other fields are core's as before")
  }

  test("a ledger refuses an account that breaks the rules") {
    val account = rdg[Account](using LedgerFixtures.accounts)
    val overdrawn = account.copy(balance = -account.overdraftLimit - BigDecimal("0.01"))

    intercept[IllegalArgumentException](Ledger.of(Seq(overdrawn)))
    intercept[IllegalArgumentException](Ledger.of(Seq(account, account.copy(owner = rdg[Owner]))))
    assertEquals(Ledger.of(Seq(account)).accounts, Map(account.iban -> account))
  }
}
