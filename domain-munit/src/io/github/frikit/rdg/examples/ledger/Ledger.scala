/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.ledger

/** The accounts of a bank, by IBAN, and the transfers between them. Immutable: each transfer gives a new ledger. */
final case class Ledger(accounts: Map[String, Account]) {

  /** The ledger after `transfer`, or why it is refused; a refused transfer changes nothing. */
  def transfer(transfer: Transfer): Either[Rejection, Ledger] =
    (accounts.get(transfer.from), accounts.get(transfer.to)) match {
      case _ if transfer.from == transfer.to => Left(Rejection.SameAccount)
      case (Some(from), Some(to)) =>
        if (from.status == AccountStatus.Frozen || to.status == AccountStatus.Frozen) Left(Rejection.AccountFrozen)
        else if (from.currency != to.currency) Left(Rejection.CurrencyMismatch)
        else if (!Ledger.isAmount(transfer.amount) || transfer.amount <= 0) Left(Rejection.InvalidAmount)
        else if (from.balance - transfer.amount < -from.overdraftLimit) Left(Rejection.InsufficientFunds)
        else
          Right(
            Ledger(
              accounts
                .updated(from.iban, from.copy(balance = from.balance - transfer.amount))
                .updated(to.iban, to.copy(balance = to.balance + transfer.amount))
            )
          )
      case _ => Left(Rejection.UnknownAccount)
    }

  /** Applies the transfers in order, and gives the final ledger with the outcome of each. */
  def applyAll(transfers: Seq[Transfer]): (Ledger, List[Either[Rejection, Transfer]]) =
    transfers.foldLeft((this, List.empty[Either[Rejection, Transfer]])) { case ((ledger, outcomes), next) =>
      ledger.transfer(next) match {
        case Left(rejection) => (ledger, Left(rejection) :: outcomes)
        case Right(after) => (after, Right(next) :: outcomes)
      }
    } match { case (ledger, outcomes) => (ledger, outcomes.reverse) }

  /** The money the bank holds in each currency. */
  def totals: Map[String, BigDecimal] =
    accounts.values.groupMapReduce(_.currency)(_.balance)(_ + _)
}

object Ledger {

  /** A ledger of these accounts; fails when two share an IBAN or an account breaks [[isValid]]. */
  def of(accounts: Seq[Account]): Ledger = {
    require(accounts.map(_.iban).distinct.size == accounts.size, "two accounts share an IBAN")
    accounts.find(!isValid(_)).foreach(account => throw new IllegalArgumentException(s"invalid account $account"))
    Ledger(accounts.map(account => account.iban -> account).toMap)
  }

  /** An amount of money: at most two decimals. */
  def isAmount(value: BigDecimal): Boolean = value.scale <= 2 ||
    value == value.setScale(2, BigDecimal.RoundingMode.DOWN)

  /** An account the bank can hold: amounts of money, a balance within the overdraft limit, non-negative limits. */
  def isValid(account: Account): Boolean =
    Seq(account.balance, account.overdraftLimit).forall(isAmount) &&
      account.overdraftLimit >= 0 && account.balance >= -account.overdraftLimit &&
      account.limits.values.forall(limit => isAmount(limit) && limit >= 0)
}
