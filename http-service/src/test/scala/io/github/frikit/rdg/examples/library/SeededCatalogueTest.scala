/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import io.github.frikit.rdg.scaladsl.*
import io.github.frikit.rdg.scalatest.RdgSuite
import org.scalatest.funsuite.AnyFunSuite

/** A suite pinned to one seed with `rdgSeed`: every test starts the same stream, and the same seed gives the same data. */
class SeededCatalogueTest extends AnyFunSuite with RdgSuite {

  private val Pinned = 20261130L

  override protected def rdgSeed: Option[Long] = Some(Pinned)

  test("the pin of the suite seeds the session of each test") {
    assert(rdgSession.config.getSeed.getAsLong == Pinned)
  }

  test("the same seed gives the same requests, and the service the same responses") {
    val fromTheTest = rdgList[NewBook](25)(using LibraryFixtures.books)
    val fromASessionOfOnesOwn = rdgList[NewBook](25)(using LibraryFixtures.books(using Rdg.seeded(Pinned)))
    assert(fromTheTest == fromASessionOfOnesOwn)

    val (one, two) = (TestClient(), TestClient())
    fromTheTest.zip(fromASessionOfOnesOwn).foreach((a, b) => assert(one.post("/books", a) == two.post("/books", b)))
  }

  test("another seed gives other requests") {
    val first = rdgList[NewBook](10)(using LibraryFixtures.books(using Rdg.seeded(1L)))
    val second = rdgList[NewBook](10)(using LibraryFixtures.books(using Rdg.seeded(2L)))
    assert(first.map(_.isbn).intersect(second.map(_.isbn)).isEmpty)
  }

  test("calls in one session continue its stream: rdg, rdgList and rdgGenerator take turns") {
    given Rdg = LibraryFixtures.books(using rdgSession)
    val first = rdg[NewBook]
    val next = rdgList[NewBook](3)
    val more = rdgGenerator[NewBook].take(2)
    assert((first :: next ++ more).map(_.isbn).distinct.size == 6)
    assert(rdgList[NewBook](6)(using LibraryFixtures.books(using Rdg.seeded(Pinned))) == first :: next ++ more)
  }

  test("a session handed over with using generates the same inside an IO") {
    val session = rdgSession
    val inside = IO(rdg[NewBook](using LibraryFixtures.books(using session))).unsafeRunSync()
    assert(inside == rdg[NewBook](using LibraryFixtures.books(using Rdg.seeded(Pinned))))
  }
}
