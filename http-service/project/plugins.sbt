// The plugins, and the sources of the compiler bridge that sbt compiles for this meta-build, come from Maven Central
// alone: sbt's default resolvers put Ivy local (~/.ivy2/local) first.
externalResolvers := Seq(Resolver.DefaultMavenRepository)
scalaCompilerBridgeResolvers := Seq(Resolver.DefaultMavenRepository)
addSbtPlugin("org.scalameta" % "sbt-scalafmt" % "2.6.2")
