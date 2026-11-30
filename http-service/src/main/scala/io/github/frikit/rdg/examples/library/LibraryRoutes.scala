/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import cats.effect.IO
import io.circe.Decoder
import org.http4s.circe.CirceEntityCodec.*
import org.http4s.dsl.io.*
import org.http4s.{HttpRoutes, Request, Response}

/**
 * The service's routes:
 *
 *   - `POST /books` adds a title: 201 with the book, 400 with the problems of an invalid request, 409 for an ISBN the
 *     catalogue has;
 *   - `GET /books` lists the catalogue, `GET /books/<isbn>` gives one title or 404;
 *   - `POST /loans` lends a copy: 201 with the loan, 400, 404 for an unknown ISBN, 409 when no copy is on the shelf;
 *   - `POST /loans/<id>/return` takes the copy back: 200 with the loan, 404, or 409 when it is already back.
 *
 * `thisYear` bounds the year a title was published.
 */
final class LibraryRoutes(library: Library, thisYear: Int) {

  val routes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case request @ POST -> Root / "books" =>
      withBody[NewBook](request) { book =>
        Validation.newBook(book, thisYear) match {
          case Nil => library.add(book).flatMap(_.fold(refused, Created(_)))
          case problems => BadRequest(Problems(problems))
        }
      }
    case GET -> Root / "books" => library.books.flatMap(Ok(_))
    case GET -> Root / "books" / isbn =>
      library.book(isbn).flatMap(_.fold(NotFound(Problems.of("isbn", s"no book has ISBN $isbn")))(Ok(_)))
    case request @ POST -> Root / "loans" =>
      withBody[NewLoan](request) { loan =>
        Validation.newLoan(loan) match {
          case Nil => library.lend(loan).flatMap(_.fold(refused, Created(_)))
          case problems => BadRequest(Problems(problems))
        }
      }
    case POST -> Root / "loans" / LongVar(id) / "return" => library.giveBack(id).flatMap(_.fold(refused, Ok(_)))
  }

  /** A body that is not the JSON of `A` is a 400 too, with the decoder's message, rather than http4s's 422. */
  private def withBody[A: Decoder](request: Request[IO])(handle: A => IO[Response[IO]]): IO[Response[IO]] =
    request.attemptAs[A].value.flatMap {
      case Left(failure) => BadRequest(Problems.of("body", failure.message))
      case Right(body) => handle(body)
    }

  private def refused(refusal: Refusal): IO[Response[IO]] = refusal match {
    case Refusal.DuplicateIsbn(isbn) => Conflict(Problems.of("isbn", s"the catalogue already has ISBN $isbn"))
    case Refusal.UnknownBook(isbn) => NotFound(Problems.of("isbn", s"no book has ISBN $isbn"))
    case Refusal.NoCopyAvailable(isbn) => Conflict(Problems.of("isbn", s"no copy of $isbn is on the shelf"))
    case Refusal.UnknownLoan(id) => NotFound(Problems.of("id", s"no loan has id $id"))
    case Refusal.AlreadyReturned(id) => Conflict(Problems.of("id", s"loan $id is already returned"))
  }
}
