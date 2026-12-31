package com.fcd.studio

import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.PolicyView
import com.fcd.studio.store.FcdVersions
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** A FCD-studio on temporary folders: FCD-basis from the fixture, an empty workspace and ShowKitchen with a .git. */
class TestKit(
    basis: String = "fcd-basis.fcd.yaml",
    withBasis: Boolean = true,
) {
    val root: Path = Files.createTempDirectory("fcd-studio-test")
    val basisDir: Path = root.resolve("fcd-basis")
    val workspace: Path = root.resolve("werkmap")
    val sk: Path = root.resolve("sk-bestellen")
    val clock: Clock = Clock.fixed(Instant.parse("2026-12-19T10:00:00Z"), ZoneOffset.UTC)
    val versions = FcdVersions("0.1.0", "0.8.0", "0.5.0")
    val service: StudioService

    init {
        Files.createDirectories(basisDir.resolve("fcd"))
        Files.writeString(basisDir.resolve("fcd/fcd-basis.fcd.yaml"), resource("fixtures/fcd-basis/fcd/$basis"))
        Files.createDirectories(workspace)
        Files.createDirectories(sk.resolve(".git"))
        Files.writeString(sk.resolve(".git/HEAD"), "ref: refs/heads/main\n")
        Files.createDirectories(sk.resolve("fcd"))
        Files.writeString(sk.resolve("README.md"), resource("fixtures/sk-bestellen/README.md"))
        Files.writeString(sk.resolve("fcd/sk-bestellen.fcd.yaml"), resource("fixtures/sk-bestellen/fcd/sk-bestellen.fcd.yaml"))
        service = StudioService(if (withBasis) basisDir else null, workspace, sk, versions, clock)
    }

    companion object {
        fun resource(path: String): String =
            TestKit::class.java
                .getResourceAsStream("/$path")
                ?.readAllBytes()
                ?.toString(Charsets.UTF_8) ?: error("$path ontbreekt")

        fun fixtureBasis(): Fcd = FcdYaml.parse(resource("fixtures/fcd-basis/fcd/fcd-basis.fcd.yaml")).fcd

        fun nextBasisText(): String = resource("fixtures/fcd-basis-1.1.0.fcd.yaml")

        fun startContent(): Fcd = FcdYaml.parse(resource("start-fcd-basis.fcd.yaml")).fcd

        /** The edit of a policy as the view sends it: everything as it is now. */
        fun editOf(v: PolicyView): PolicyEdit =
            PolicyEdit(
                title = v.title,
                principles = v.principles,
                perspectives = v.perspectives,
                step = v.step,
                gate = v.gate,
                production = v.production,
                nonNegotiable = v.nonNegotiable,
                compliance = v.compliance,
                explanation = v.explanation,
                replaces = v.replaces,
            )
    }
}
