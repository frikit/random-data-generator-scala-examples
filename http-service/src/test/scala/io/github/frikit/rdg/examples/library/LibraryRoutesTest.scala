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
 * The routes, called in-process with requests from `rdg[A]` and `rdgList[A]`. `RdgSuite` gives each test a
 * seeded session; a failing test prints its seed and the commands that replay it.
 */
class LibraryRoutesTest extends AnyFunSuite with RdgSuite {

  test("every generated valid book is created, and the catalogue gives it back") {
    val client = TestClient()
    val books = rdgList[NewBook](100)(using LibraryFixtures.books)

    books.foreach { book =>
      val (status, body) = client.post("/books", book)
      assert(status == Status.Created, body)
      assert(body.to[Book] == stored(book))
    }

    val (_, catalogue) = client.get("/books")
    assert(catalogue.to[List[Book]] == books.map(stored).sortBy(_.isbn))
    books.foreach(book => assert(client.get(s"/books/${book.isbn}") == (Status.Ok, stored(book).asJsonValue)))
  }

  test("a valid book with one broken field is refused with 400, which names that field") {
    val client = TestClient()
    val breakages: List[(String, NewBook => NewBook)] = List(
      "isbn" -> (book => book.copy(isbn = book.isbn.init + ((book.isbn.last.asDigit + 1) % 10))),
      "title" -> (_.copy(title = "  ")),
      "author" -> (_.copy(author = "x" * 121)),
      "publishedYear" -> (_.copy(publishedYear = LibraryFixtures.ThisYear + 1)),
      "copies" -> (_.copy(copies = 0)),
      "subjects" -> (_.copy(subjects = List.fill(6)("History"))),
      "subtitle" -> (_.copy(subtitle = Some("")))
    )

    for (book <- rdgList[NewBook](40)(using LibraryFixtures.books); (field, break) <- breakages) {
      val (status, body) = client.post("/books", break(book))
      assert(status == Status.BadRequest, s"$field of $book")
      assert(body.problemFields == List(field))
    }
    assert(client.get("/books") == (Status.Ok, Json.arr()))
  }

  test("a book from core without overrides is refused: core does not know what an ISBN is") {
    val client = TestClient()
    // Random letters for isbn, title and author, and any Int for publishedYear and copies.
    rdgList[NewBook](20).foreach { book =>
      val (status, body) = client.post("/books", book)
      assert(status == Status.BadRequest)
      assert(body.problemFields.contains("isbn"), s"$book: $body")
    }
  }

  test("a second book with the same ISBN is refused with 409") {
    val client = TestClient()
    val List(first, second) = rdgList[NewBook](2)(using LibraryFixtures.books): @unchecked

    assert(client.post("/books", first)._1 == Status.Created)
    val (status, body) = client.post("/books", second.copy(isbn = first.isbn))
    assert(status == Status.Conflict)
    assert(body.problemFields == List("isbn"))
  }

  test("a body that is not a book is refused with 400") {
    val client = TestClient()
    val book = rdg[NewBook](using LibraryFixtures.books)

    val (status, body) = client.postJson("/books", Json.obj("isbn" -> Json.fromString(book.isbn)))
    assert(status == Status.BadRequest)
    assert(body.problemFields == List("body"))
    assert(client.postText("/books", "not json")._1 == Status.BadRequest)
  }

  test("loans never lend more copies than the library holds, and returns put them back") {
    val client = TestClient()
    val books = rdgList[NewBook](20)(using LibraryFixtures.books)
    books.foreach(book => assert(client.post("/books", book)._1 == Status.Created))
    val requests = rdgList[NewLoan](150)(using LibraryFixtures.loans(books.map(_.isbn).toIndexedSeq))

    val responses = requests.map(request => request -> client.post("/loans", request))

    // An independent count: per title, the first `copies` requests are lent and the rest find no copy.
    val copies = books.map(book => book.isbn -> book.copies).toMap
    val lentPerTitle = requests.groupBy(_.isbn).map((isbn, asked) => isbn -> math.min(asked.size, copies(isbn)))
    val loans = responses.collect { case (_, (Status.Created, body)) => body.to[Loan] }
    assert(loans.groupBy(_.isbn).view.mapValues(_.size).toMap == lentPerTitle)
    assert(responses.forall { case (_, (status, _)) => status == Status.Created || status == Status.Conflict })
    assert(responses.collect { case (request, (Status.Created, body)) => body.to[Loan].email == request.email }.forall(
      identity
    ))
    books.foreach { book =>
      val (_, body) = client.get(s"/books/${book.isbn}")
      assert(body.to[Book].available == book.copies - lentPerTitle.getOrElse(book.isbn, 0))
    }

    loans.foreach(loan => assert(client.postJson(s"/loans/${loan.id}/return", Json.obj())._1 == Status.Ok))
    assert(client.get("/books")._2.to[List[Book]].forall(book => book.available == book.copies))
    loans.headOption.foreach(loan =>
      assert(client.postJson(s"/loans/${loan.id}/return", Json.obj())._1 == Status.Conflict)
    )
  }

  test("a loan of a title the catalogue does not have is 404, and an invalid one is 400") {
    val client = TestClient()
    val book = rdg[NewBook](using LibraryFixtures.books)
    val loan = rdg[NewLoan](using LibraryFixtures.loans(IndexedSeq(book.isbn)))

    assert(client.post("/loans", loan)._1 == Status.NotFound)
    val (status, body) = client.post("/loans", loan.copy(email = "nobody"))
    assert(status == Status.BadRequest)
    assert(body.problemFields == List("email"))
  }

  /**
   * The book the catalogue must store for a request, written out here rather than taken from `Book.from`, so that a
   * fault there does not pass unnoticed.
   */
  private def stored(book: NewBook): Book =
    Book(
      book.isbn,
      book.title.trim,
      book.author.trim,
      book.publishedYear,
      book.copies,
      available = book.copies,
      book.subjects.map(_.trim),
      book.subtitle.map(_.trim)
    )

  extension (book: Book) private def asJsonValue: Json = io.circe.Encoder[Book].apply(book)
}
