// A lending library's HTTP service on http4s, tested with ScalaTest and random-data-generator.

// The random-data-generator builds this showcase uses: the pins in ../rdg.properties (scripts/verify_pins.sh).
val rdgCoreVersion = "0.1.0-dev.8b5f659f4bf7"
val rdgScalaVersion = "0.1.0-dev.82a4377a643a"

val http4sVersion = "0.23.39"
val circeVersion = "0.14.17"
val scalaTestVersion = "3.2.20"

ThisBuild / scalaVersion := "3.3.9"
ThisBuild / organization := "io.github.frikit.rdg.examples"

// The family's development builds come from the repository's own Maven repository, which only the install scripts
// write; everything else comes from Maven Central. Neither Maven local nor Ivy local takes part.
val localRepository = settingKey[File]("The repository's own Maven repository, .rdg-local-repo/.")
val rdgRecordCheck = taskKey[Unit]("Fails when .rdg-local-repo/ holds a family jar the install scripts did not record.")

lazy val root = (project in file("."))
  .settings(
    name := "http-service",
    localRepository := ((ThisBuild / baseDirectory).value / ".." / ".rdg-local-repo").getCanonicalFile,
    externalResolvers := Seq(
      "rdg-local-repo" at localRepository.value.toURI.toString,
      Resolver.DefaultMavenRepository
    ),
    scalaCompilerBridgeResolvers := Seq(Resolver.DefaultMavenRepository),
    // Refuses a jar in .rdg-local-repo/ that the install scripts did not build and record, before resolution, so that
    // a missing jar gives the hint to run them rather than sbt's resolution error.
    rdgRecordCheck := {
      val problems = RdgLocalRepository.problems(
        localRepository.value,
        Seq(
          RdgLocalRepository.Module("random-data-generator-core", rdgCoreVersion, "rdg-core-revision.txt"),
          RdgLocalRepository.Module("random-data-generator-scala_3", rdgScalaVersion, "rdg-scala-revision.txt"),
          RdgLocalRepository.Module("random-data-generator-scalatest_3", rdgScalaVersion, "rdg-scala-revision.txt")
        )
      )
      if (problems.nonEmpty) sys.error(problems.mkString("\n"))
    },
    update := update.dependsOn(rdgRecordCheck).value,
    scalacOptions ++= Seq("-release", "17", "-deprecation", "-feature", "-unchecked", "-Werror"),
    libraryDependencies ++= Seq(
      "org.http4s" %% "http4s-ember-server" % http4sVersion,
      "org.http4s" %% "http4s-dsl" % http4sVersion,
      "org.http4s" %% "http4s-circe" % http4sVersion,
      "io.circe" %% "circe-core" % circeVersion,
      "io.github.frikit" % "random-data-generator-core" % rdgCoreVersion % Test,
      "io.github.frikit" %% "random-data-generator-scala" % rdgScalaVersion % Test,
      "io.github.frikit" %% "random-data-generator-scalatest" % rdgScalaVersion % Test,
      "org.scalatest" %% "scalatest" % scalaTestVersion % Test
    ),
    // ReplayTest replaces System.err while its inner suite runs, to read the seed report; run the suites one after the
    // other, so that no other suite's report lands in its capture.
    Test / parallelExecution := false,
    // The service's main class runs in a JVM of its own, so that Ctrl+C stops the server and not sbt.
    run / fork := true
  )
