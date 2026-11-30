/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

/** The rules a request must keep; each broken rule is one [[Problem]], named after the field. */
object Validation {

  val FirstPrintedYear = 1450
  val MaxTitleLength = 200
  val MaxAuthorLength = 120
  val MaxCopies = 50
  val MaxSubjects = 5
  val MaxSubjectLength = 40

  /** The problems of a new title; empty when the library can add it. */
  def newBook(book: NewBook, thisYear: Int): List[Problem] =
    List(
      isbn(book.isbn),
      text("title", book.title, MaxTitleLength),
      text("author", book.author, MaxAuthorLength),
      Option.when(book.publishedYear < FirstPrintedYear || book.publishedYear > thisYear)(
        Problem("publishedYear", s"must be between $FirstPrintedYear and $thisYear")
      ),
      Option.when(book.copies < 1 || book.copies > MaxCopies)(
        Problem("copies", s"must be between 1 and $MaxCopies")
      ),
      Option.when(book.subjects.size > MaxSubjects)(Problem("subjects", s"must have at most $MaxSubjects entries")),
      book.subjects.zipWithIndex.collectFirst {
        case (subject, index) if subject.isBlank || subject.trim.length > MaxSubjectLength =>
          Problem(s"subjects[$index]", s"must be 1 to $MaxSubjectLength characters")
      },
      book.subtitle.flatMap(text("subtitle", _, MaxTitleLength))
    ).flatten

  /** The problems of a loan request; empty when it names a valid ISBN and email address. */
  def newLoan(loan: NewLoan): List[Problem] =
    List(isbn(loan.isbn), email(loan.email)).flatten

  /** An ISBN-13: 13 digits with the prefix 978 or 979 and a correct check digit. */
  def isbn(value: String): Option[Problem] =
    if (!value.matches("97[89][0-9]{10}")) Some(Problem("isbn", "must be an ISBN-13 of 13 digits, without hyphens"))
    else {
      val digits = value.map(_.asDigit)
      val sum = digits.take(12).zipWithIndex.map((digit, index) => if (index % 2 == 0) digit else digit * 3).sum
      Option.when((10 - sum % 10) % 10 != digits(12))(Problem("isbn", "has a wrong check digit"))
    }

  private def email(value: String): Option[Problem] =
    Option.when(!value.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))(Problem("email", "must be an email address"))

  private def text(field: String, value: String, maxLength: Int): Option[Problem] =
    Option.when(value.isBlank || value.trim.length > maxLength)(
      Problem(field, s"must be 1 to $maxLength characters")
    )
}
