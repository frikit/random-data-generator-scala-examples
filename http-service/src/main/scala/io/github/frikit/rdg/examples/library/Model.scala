/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import io.circe.Codec

/** The body of `POST /books`: a title the library adds to its catalogue, with the number of copies it holds. */
final case class NewBook(
    isbn: String,
    title: String,
    author: String,
    publishedYear: Int,
    copies: Int,
    subjects: List[String],
    subtitle: Option[String]
) derives Codec.AsObject

/** A title of the catalogue; `available` is the number of copies on the shelf. */
final case class Book(
    isbn: String,
    title: String,
    author: String,
    publishedYear: Int,
    copies: Int,
    available: Int,
    subjects: List[String],
    subtitle: Option[String]
) derives Codec.AsObject

object Book {

  /** A new title, with every copy on the shelf. */
  def from(book: NewBook): Book = Book(
    isbn = book.isbn,
    title = book.title.trim,
    author = book.author.trim,
    publishedYear = book.publishedYear,
    copies = book.copies,
    available = book.copies,
    subjects = book.subjects.map(_.trim),
    subtitle = book.subtitle.map(_.trim)
  )
}

/** The body of `POST /loans`: a member, known by email, borrows a copy of a title. */
final case class NewLoan(isbn: String, email: String) derives Codec.AsObject

/** A loan; `returned` is false while the member holds the copy. */
final case class Loan(id: Long, isbn: String, email: String, returned: Boolean) derives Codec.AsObject

/** One reason a request is refused. */
final case class Problem(field: String, message: String) derives Codec.AsObject

/** The body of every response that refuses a request. */
final case class Problems(problems: List[Problem]) derives Codec.AsObject

object Problems {
  def of(field: String, message: String): Problems = Problems(List(Problem(field, message)))
}
