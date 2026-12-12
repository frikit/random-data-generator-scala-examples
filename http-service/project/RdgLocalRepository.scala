/*
 * Copyright (c) 2026 random-data-generator contributors
 *
 * Licensed under the MIT License. See LICENSE in the project root for license information.
 */

import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.regex.Pattern

/**
 * The check that the development builds of random-data-generator in the repository's .rdg-local-repo/ are the ones
 * that scripts/install_core.sh and scripts/install_scala.sh built: each jar has a record of the commit it was built
 * from and its SHA-256, and the commit must be the one the version is named after: <X.Y.Z>-dev.<first 12 characters>,
 * with X.Y.Z the next release of the module's repository, for example 0.2.0-dev.<sha12>.
 * A released version comes from Maven Central and is not checked.
 */
object RdgLocalRepository {

  /** A module of the family: its artifact id, its version, and the name of the record the install script writes. */
  final case class Module(artifactId: String, version: String, record: String)

  /** Why the build cannot use the modules, or nothing when it can. */
  def problems(repository: File, modules: Seq[Module]): Seq[String] =
    modules.filter(_.version.contains("-dev.")).flatMap { module =>
      val directory = new File(repository, s"io/github/frikit/${module.artifactId}/${module.version}")
      val jar = new File(directory, s"${module.artifactId}-${module.version}.jar")
      val record = new File(directory, module.record)
      val recorded =
        if (record.isFile) new String(Files.readAllBytes(record.toPath), "UTF-8").trim.split(' ').toList else Nil
      val matches = jar.isFile &&
        (recorded match {
          case List(revision, digest) => namedAfter(module.version, revision) && digest == sha256(jar)
          case _ => false
        })
      if (matches) None
      else
        Some(
          s"$repository has no ${module.artifactId} ${module.version} recorded by the install scripts. Run " +
            "scripts/install_core.sh and scripts/install_scala.sh from the repository root and retry."
        )
    }

  /** Whether the version is <X.Y.Z>-dev. followed by exactly the first 12 characters of the revision. */
  def namedAfter(version: String, revision: String): Boolean =
    Pattern.matches(s"[0-9]+\\.[0-9]+\\.[0-9]+-dev\\.${Pattern.quote(revision.take(12))}", version)

  private def sha256(file: File): String =
    MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file.toPath)).map(byte => f"$byte%02x").mkString
}
