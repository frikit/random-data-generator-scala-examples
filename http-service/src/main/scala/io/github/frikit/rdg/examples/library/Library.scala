/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import cats.effect.{IO, Ref}

/** Why the library refuses a request that is valid in itself. */
enum Refusal {
  case DuplicateIsbn(isbn: String)
  case UnknownBook(isbn: String)
  case NoCopyAvailable(isbn: String)
  case UnknownLoan(id: Long)
  case AlreadyReturned(id: Long)
}

/** The catalogue and the loans, kept in memory. */
final class Library private (state: Ref[IO, Library.State]) {

  /** Adds a title, unless one with the same ISBN exists. */
  def add(book: NewBook): IO[Either[Refusal, Book]] = state.modify { current =>
    if (current.books.contains(book.isbn)) (current, Left(Refusal.DuplicateIsbn(book.isbn)))
    else {
      val added = Book.from(book)
      (current.copy(books = current.books.updated(added.isbn, added)), Right(added))
    }
  }

  /** Every title, ordered by ISBN. */
  def books: IO[List[Book]] = state.get.map(_.books.values.toList.sortBy(_.isbn))

  def book(isbn: String): IO[Option[Book]] = state.get.map(_.books.get(isbn))

  /** Lends a copy of a title that has one on the shelf. */
  def lend(request: NewLoan): IO[Either[Refusal, Loan]] = state.modify { current =>
    current.books.get(request.isbn) match {
      case None => (current, Left(Refusal.UnknownBook(request.isbn)))
      case Some(book) if book.available == 0 => (current, Left(Refusal.NoCopyAvailable(book.isbn)))
      case Some(book) =>
        val loan = Loan(current.nextLoanId, book.isbn, request.email.trim, returned = false)
        val next = current.copy(
          books = current.books.updated(book.isbn, book.copy(available = book.available - 1)),
          loans = current.loans.updated(loan.id, loan),
          nextLoanId = current.nextLoanId + 1
        )
        (next, Right(loan))
    }
  }

  /** Takes a copy back. */
  def giveBack(id: Long): IO[Either[Refusal, Loan]] = state.modify { current =>
    current.loans.get(id) match {
      case None => (current, Left(Refusal.UnknownLoan(id)))
      case Some(loan) if loan.returned => (current, Left(Refusal.AlreadyReturned(id)))
      case Some(loan) =>
        val returned = loan.copy(returned = true)
        val book = current.books(loan.isbn)
        val next = current.copy(
          books = current.books.updated(book.isbn, book.copy(available = book.available + 1)),
          loans = current.loans.updated(id, returned)
        )
        (next, Right(returned))
    }
  }

  /** Every loan, in the order they were made. */
  def loans: IO[List[Loan]] = state.get.map(_.loans.values.toList.sortBy(_.id))
}

object Library {

  private final case class State(books: Map[String, Book], loans: Map[Long, Loan], nextLoanId: Long)

  /** An empty library. */
  def empty: IO[Library] = Ref.of[IO, State](State(Map.empty, Map.empty, 1L)).map(new Library(_))
}
