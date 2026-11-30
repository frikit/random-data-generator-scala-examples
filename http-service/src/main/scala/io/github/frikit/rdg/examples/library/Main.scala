/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

package io.github.frikit.rdg.examples.library

import cats.effect.{IO, IOApp}
import com.comcast.ip4s.{ipv4, port}
import org.http4s.ember.server.EmberServerBuilder

import java.time.Year

/** Serves the library on http://localhost:8080 until it is stopped. */
object Main extends IOApp.Simple {

  def run: IO[Unit] =
    for {
      library <- Library.empty
      routes = LibraryRoutes(library, Year.now().getValue).routes
      _ <- EmberServerBuilder
        .default[IO]
        .withHost(ipv4"127.0.0.1")
        .withPort(port"8080")
        .withHttpApp(routes.orNotFound)
        .build
        .useForever
    } yield ()
}
