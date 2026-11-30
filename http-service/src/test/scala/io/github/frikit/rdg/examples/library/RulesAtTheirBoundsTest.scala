/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import io.circe.Json
import io.github.frikit.rdg.scaladsl.*
import io.github.frikit.rdg.scalatest.RdgSuite
import org.http4s.Status
import org.scalatest.funsuite.AnyFunSuite

/**
 * Each rule tried just past its bound and at it, on generated valid books. The bounds are written out here, not read
 * from `Validation`, so that a wrong constant there fails a test.
 */
class RulesAtTheirBoundsTest extends AnyFunSuite with RdgSuite {

  test("each rule refuses just past its bound and accepts at it") {
    val client = TestClient()
    // The field the 400 names, or None for a book the service must accept.
    val cases: List[(Option[String], NewBook => NewBook)] = List(
      Some("title") -> (_.copy(title = "x" * 201)),
      None -> (_.copy(title = "x" * 200)),
      Some("author") -> (_.copy(author = " ")),
      Some("author") -> (_.copy(author = "x" * 121)),
      None -> (_.copy(author = "x" * 120)),
      Some("publishedYear") -> (_.copy(publishedYear = 1449)),
      None -> (_.copy(publishedYear = 1450)),
      None -> (_.copy(publishedYear = 2026)),
      Some("copies") -> (_.copy(copies = 51)),
      None -> (_.copy(copies = 50)),
      Some("subjects") -> (_.copy(subjects = List.fill(6)("History"))),
      None -> (_.copy(subjects = List.fill(5)("History"))),
      Some("subjects[1]") -> (_.copy(subjects = List("History", " "))),
      Some("subjects[0]") -> (_.copy(subjects = List("x" * 41))),
      Some("subtitle") -> (_.copy(subtitle = Some("x" * 201))),
      // Thirteen digits with a correct check digit, but not the prefix of a book.
      Some("isbn") -> (_.copy(isbn = "9770000000003"))
    )
    for ((book, (expected, change)) <- rdgList[NewBook](cases.size)(using LibraryFixtures.books).zip(cases)) {
      val request = change(book)
      val (status, body) = client.post("/books", request)
      expected match {
        case Some(field) =>
          assert(status == Status.BadRequest, s"$field of $request")
          assert(body.problemFields == List(field))
        case None => assert(status == Status.Created, s"$request: $body")
      }
    }
  }

  test("what the library does not have is 404, and a loan with an invalid ISBN is 400") {
    val client = TestClient()
    val book = rdg[NewBook](using LibraryFixtures.books)

    assert(client.get(s"/books/${book.isbn}")._1 == Status.NotFound)
    assert(client.postJson("/loans/12345/return", Json.obj())._1 == Status.NotFound)
    val (status, body) = client.post("/loans", NewLoan("not-an-isbn", "reader@example.org"))
    assert(status == Status.BadRequest)
    assert(body.problemFields == List("isbn"))
  }

  test("the stored book is the request with its texts trimmed") {
    val client = TestClient()
    val book = rdg[NewBook](using LibraryFixtures.books)

    val (status, body) = client.post("/books", book.copy(title = s"  ${book.title} ", author = s" ${book.author}  "))
    assert(status == Status.Created)
    assert(body.to[Book].title == book.title)
    assert(body.to[Book].author == book.author)
    assert(body.to[Book].available == book.copies)
  }
}
