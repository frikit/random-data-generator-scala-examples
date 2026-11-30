/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

import io.github.frikit.rdg.generator.finance.BankingSafetyPolicy
import io.github.frikit.rdg.generator.{Generator, Generators, RandomDataGenerator}
import io.github.frikit.rdg.scaladsl.*

/**
 * The sessions that give the tests accounts and transfers. Each takes the test's session with `using` and builds one
 * of its own from that session's configuration, with field overrides for what the domain needs, so it follows the
 * test's seed. Every generator it adds draws from a named stream of that configuration
 * (`RandomDataGenerator.streamConfig`). Core's `Generators.ofInt(min, max)` excludes `max`.
 */
object LedgerFixtures {

  /** The currencies of the bank: two, so that some transfers cross currencies. */
  val Currencies: IndexedSeq[String] = IndexedSeq("EUR", "GBP")

  /** One account in this many is frozen. */
  val OneFrozenIn = 10

  /**
   * Accounts the bank can hold. Without overrides core already gives valid ones (`AccountGenerationSuite`), but every
   * account would have the currency of the configuration's locale (`Locale.US` unless set), balances in the millions
   * and the status Open;
   * the overrides give two currencies, balances a transfer can exhaust, and one frozen account in ten. The IBANs are
   * core's, unique within the session, which core gives only when the configuration allows banking
   * identifiers.
   */
  def accounts(using session: Rdg): Rdg = {
    val streams = RandomDataGenerator.of(session.config)
    val currency = Generators.ofInt(0, Currencies.size, streams.streamConfig("ledger.currency"))
    val balanceCents = Generators.ofInt(0, 500_001, streams.streamConfig("ledger.balance"))
    val overdraftHundreds = Generators.ofInt(0, 11, streams.streamConfig("ledger.overdraft"))
    val frozen = Generators.ofInt(0, OneFrozenIn, streams.streamConfig("ledger.frozen"))
    // Core refuses to generate banking identifiers unless the configuration allows it, since a real-looking IBAN
    // could reach a real bank; these IBANs never leave the tests.
    val ibanConfig =
      streams.streamConfig(
        "ledger.iban"
      ).toBuilder.bankingSafetyPolicy(BankingSafetyPolicy.REALISTIC_UNCLASSIFIED).build()
    Rdg(
      session.config.toBuilder
        .objectOverride(classOf[Account], "iban", Generators.ofIban(ibanConfig))
        .objectUniqueField("iban")
        .objectOverride(classOf[Account], "currency", (() => Currencies(currency.generate())): Generator[String])
        .objectOverride(classOf[Account], "balance", cents(balanceCents))
        .objectOverride(classOf[Account], "overdraftLimit", (() => BigDecimal(overdraftHundreds.generate() * 100)))
        .objectOverride(
          classOf[Account],
          "status",
          (() => if (frozen.generate() == 0) AccountStatus.Frozen else AccountStatus.Open): Generator[AccountStatus]
        )
        .build()
    )
  }

  /**
   * Transfers between the accounts of `ledger`: one in twenty names an account the ledger does not have, and one in
   * seven has an amount that is not positive, so that every rule of the ledger is exercised.
   */
  def transfers(ledger: Ledger)(using session: Rdg): Rdg = {
    val ibans = ledger.accounts.keys.toIndexedSeq.sorted
    val streams = RandomDataGenerator.of(session.config)
    def account(stream: String): Generator[String] = {
      val index = Generators.ofInt(0, ibans.size, streams.streamConfig(s"ledger.$stream"))
      val unknown = Generators.ofInt(0, 20, streams.streamConfig(s"ledger.$stream-unknown"))
      () => if (unknown.generate() == 0) "XX00UNKNOWN" else ibans(index.generate())
    }
    Rdg(
      session.config.toBuilder
        .objectOverride(classOf[Transfer], "from", account("from"))
        .objectOverride(classOf[Transfer], "to", account("to"))
        .objectOverride(
          classOf[Transfer],
          "amount",
          cents(Generators.ofInt(-50_000, 300_001, streams.streamConfig("ledger.amount")))
        )
        .build()
    )
  }

  private def cents(generator: Generator[Integer]): Generator[BigDecimal] =
    () => BigDecimal(generator.generate().longValue, 2)
}
