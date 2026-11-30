/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import io.circe.syntax.*
import io.circe.{Decoder, Encoder, Json}
import org.http4s.circe.CirceEntityCodec.*
import org.http4s.{Method, Request, Status, Uri}

/**
 * Calls the routes of a new, empty library in-process, synchronously: each call runs the route with `unsafeRunSync()`
 * on the test's thread and returns the status and the JSON body. Tests generate their request bodies before they call
 * it, in the test body, where the test's session is.
 */
final class TestClient {

  private val app = LibraryRoutes(Library.empty.unsafeRunSync(), LibraryFixtures.ThisYear).routes.orNotFound

  def get(path: String): (Status, Json) = send(Request[IO](Method.GET, uri(path)))

  def post[A: Encoder](path: String, body: A): (Status, Json) = postJson(path, body.asJson)

  def postJson(path: String, body: Json): (Status, Json) = send(Request[IO](Method.POST, uri(path)).withEntity(body))

  def postText(path: String, body: String): (Status, Json) =
    send(Request[IO](Method.POST, uri(path)).withEntity(body))

  private def send(request: Request[IO]): (Status, Json) =
    app.run(request).flatMap(response => response.as[Json].map(response.status -> _)).unsafeRunSync()

  private def uri(path: String): Uri = Uri.unsafeFromString(path)
}

/** Reads a response body. */
extension (json: Json) {
  def to[A: Decoder]: A = json.as[A].fold(failure => throw new AssertionError(s"$failure in $json"), identity)
  def problemFields: List[String] = json.to[Problems].problems.map(_.field)
}
