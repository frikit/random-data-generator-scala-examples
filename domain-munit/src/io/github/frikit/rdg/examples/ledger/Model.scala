/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

/**
 * Whether an account takes part in transfers. It extends `java.lang.Enum`, so the JVM sees an enum, which core
 * generates; a plain Scala 3 `enum` is not generated.
 */
enum AccountStatus extends java.lang.Enum[AccountStatus] {
  case Open, Frozen
}

/** The person an account belongs to. */
final case class Owner(firstName: String, lastName: String, email: String, phone: Option[String])

/**
 * A current account. `balance` may go below zero down to `-overdraftLimit`; amounts have at most two decimals.
 * `limits` names daily limits by channel (`"card"`, `"online"`), and `tags` are the bank's labels.
 */
final case class Account(
    iban: String,
    owner: Owner,
    currency: String,
    balance: BigDecimal,
    overdraftLimit: BigDecimal,
    status: AccountStatus,
    tags: Set[String],
    limits: Map[String, BigDecimal],
    nickname: Option[String]
)

/** An order to move `amount` from one account to another of the same currency. */
final case class Transfer(from: String, to: String, amount: BigDecimal, reference: Option[String])

/** Why the ledger refuses a transfer. */
enum Rejection {
  case SameAccount, UnknownAccount, AccountFrozen, CurrencyMismatch, InvalidAmount, InsufficientFunds
}
