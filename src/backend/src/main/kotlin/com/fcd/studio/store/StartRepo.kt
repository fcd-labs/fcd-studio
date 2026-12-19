package com.fcd.studio.store

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.Kind
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

/** The versions of the product FCD that a new FCD-‹naam› records (fcd-versies.env). */
data class FcdVersions(
    val studio: String,
    val pipeline: String,
    val dashboard: String,
)

/** The practical files of FCD-pipeline and FCD-dashboard, when a FCD does not have them yet. */
object Practical {
    private val f = JsonNodeFactory.instance

    private fun doc(
        kind: String,
        name: String,
        title: String,
    ): ObjectNode =
        f.objectNode().apply {
            put("apiVersion", "fcd/v0")
            put("kind", kind)
            putObject("metadata").put("name", name).put("title", title)
        }

    fun pipeline(id: String): String {
        val env = doc("Environment", id, "lokaal")
        env.putObject("spec").apply {
            put("composeProjectPrefix", id)
            putObject("ports").put("dashboard", 8070).put("registry", 8071).put("registry-ui", 8072)
        }
        return FcdYaml.writeNodes(
            listOf(env),
            "# pipeline-$id.fcd.yaml: de praktische zaken van FCD-pipeline, zoals de omgeving en de poorten (Environment).\n" +
                "# Startinhoud van FCD-studio; de eigenaar past hem aan.\n",
        )
    }

    fun dashboard(
        id: String,
        title: String,
        dashboardVersion: String,
    ): String {
        val d = doc("Dashboard", "dashboard", "Dashboard")
        d.putObject("spec").apply {
            putObject("uses").put("subProduct", "fcd-dashboard").put("version", dashboardVersion)
            putObject("live").apply {
                put("layout", "stacked")
                putObject("presentation").put("title", "$title – live")
            }
        }
        return FcdYaml.writeNodes(
            listOf(d),
            "# dashboard-$id.fcd.yaml: de praktische zaken van FCD-dashboard, zoals de titel en de layout (Dashboard).\n" +
                "# Startinhoud van FCD-studio; de eigenaar past hem aan.\n",
        )
    }

    /** Copies a practical file of FCD-basis for a FCD-‹naam›: same content, other names. */
    fun rename(
        text: String,
        id: String,
        title: String,
    ): String {
        val nodes = FcdYaml.nodes(text)
        val out =
            nodes.map { n ->
                val c = n.deepCopy<JsonNode>() as ObjectNode
                when (c.path("kind").asText()) {
                    "Environment" -> {
                        (c.get("metadata") as? ObjectNode)?.put("name", id)
                        (c.get("spec") as? ObjectNode)?.put("composeProjectPrefix", id)
                    }

                    "Dashboard" -> {
                        ((c.path("spec").get("live") as? ObjectNode)?.get("presentation") as? ObjectNode)?.put("title", "$title – live")
                    }
                }
                c
            }
        val header = text.lineSequence().takeWhile { it.startsWith("#") }.joinToString("\n") { it.replace("basis", id) }
        return FcdYaml.writeNodes(out, if (header.isEmpty()) "" else header + "\n")
    }
}

/**
 * S5: the start of the own repo fcd-‹naam›, from FCD-basis. FCD-studio makes the folder; git init and the repository
 * on GitHub are done by the owner (FCD-studio does nothing with git and has no token).
 */
class StartRepo(
    private val workspace: Path,
    private val showKitchen: Path?,
    private val versions: FcdVersions,
) {
    fun create(
        basis: FcdFolder,
        id: String,
        title: String,
        owner: String?,
    ): FcdFolder {
        if (id == FcdFolder.BASIS) throw EditError("de naam 'basis' is van FCD-basis")
        val root = workspace.resolve("fcd-$id")
        if (Files.exists(root)) throw EditError("de map fcd-$id bestaat al")
        val basisText = basis.publishedText() ?: throw EditError("FCD-basis heeft nog geen fcd-basis.fcd.yaml")
        val basisFcd = FcdYaml.parse(basisText).fcd
        val folder = FcdFolder(root, id)

        // The way of working: the policies of FCD-basis, all comply, without explains.
        var fcd = Fcd(basisFcd.docs.filterNot { it.kind == Kind.Factory || it.kind == Kind.Explanation })
        fcd = fcd.map { if (it.kind == Kind.Policy) it.with("compliance", null).with("replaces", null) else it }
        fcd = Edits.putFactory(fcd, folder.fcdName, title, "0.1.0", owner, basisFcd.version)
        FcdFolder.write(folder.published, FcdYaml.write(fcd, folder.fileName))
        FcdFolder.write(
            folder.pipelineFile,
            FcdFolder.read(basis.pipelineFile)?.let { Practical.rename(it, id, title) } ?: Practical.pipeline(id),
        )
        FcdFolder.write(
            folder.dashboardFile,
            FcdFolder.read(basis.dashboardFile)?.let { Practical.rename(it, id, title) }
                ?: Practical.dashboard(id, title, versions.dashboard),
        )
        FcdFolder.write(folder.basisCopy, basisText)
        FcdFolder.write(root.resolve("platen").resolve(".gitkeep"), "")
        FcdFolder.write(root.resolve("fcd-versies.env"), versionsEnv())
        FcdFolder.write(root.resolve("README.md"), readme(id, title, owner, basisFcd.version))
        FcdFolder.write(root.resolve("doc").resolve("intent.md"), intent(id, title, owner))
        copyShowKitchen(root.resolve("showkitchen").resolve("sk-bestellen"))
        return folder
    }

    private fun versionsEnv(): String =
        """
        |# Vastgelegde versies van het product FCD: de container-images, met tag en digest.
        |# Compose leest dit bestand direct. De images staan in ghcr.io/fcd-labs; publiceren hoort bij de release-stap van FCD-pipeline.
        |# Zolang een image nog niet gepubliceerd is, is de digest leeg (explain in fcd-studio, doc/changes/explains-eerste-versie.md).
        |FCD_STUDIO_IMAGE=ghcr.io/fcd-labs/fcd-studio
        |FCD_STUDIO_TAG=${versions.studio}
        |FCD_STUDIO_DIGEST=
        |FCD_PIPELINE_IMAGE=ghcr.io/fcd-labs/fcd-pipeline
        |FCD_PIPELINE_TAG=${versions.pipeline}
        |FCD_PIPELINE_DIGEST=
        |FCD_DASHBOARD_IMAGE=ghcr.io/fcd-labs/fcd-dashboard
        |FCD_DASHBOARD_TAG=${versions.dashboard}
        |FCD_DASHBOARD_DIGEST=
        |
        """.trimMargin()

    private fun readme(
        id: String,
        title: String,
        owner: String?,
        basisVersion: String?,
    ): String =
        """
        |# fcd-$id
        |
        |**$title**: een showcase van [Full Circle Delivery](https://fcd-labs.github.io/fcd/), gemaakt met FCD-studio vanuit FCD-basis${basisVersion?.let {
            " $it"
        } ?: ""}.
        |Eigenaar: ${owner ?: "‹eigenaar›"}.
        |
        || | Wat |
        ||---|---|
        || Intent | [doc/intent.md](doc/intent.md) |
        || De way of working | [fcd/fcd-$id.fcd.yaml](fcd/fcd-$id.fcd.yaml): de policies, comply of explain, met de versie van FCD-basis |
        || FCD-pipeline | [fcd/pipeline-$id.fcd.yaml](fcd/pipeline-$id.fcd.yaml) |
        || FCD-dashboard | [fcd/dashboard-$id.fcd.yaml](fcd/dashboard-$id.fcd.yaml) |
        || Platen | [platen/](platen/): gegenereerd door FCD-studio |
        || Versies van het product FCD | [fcd-versies.env](fcd-versies.env) |
        || ShowKitchen | [showkitchen/sk-bestellen/](showkitchen/sk-bestellen/): als kopie |
        |
        |## Randvoorwaarden
        |
        |Een container-runtime met Compose (zoals Docker) en git, op je eigen device.
        |
        |## Werken aan je FCD
        |
        |Je werkt in FCD-studio, in de browser. FCD-studio werkt op deze map: hij schrijft `fcd/`, `platen/` en `.studio/`.
        |Zie de README van [fcd-studio](https://github.com/fcd-labs/fcd-studio) voor het starten.
        |
        |`.studio/` hoort bij FCD-studio: het concept waaraan je werkt en de FCD-basis waarop deze FCD gebaseerd is.
        |
        |## Eerste keer
        |
        |FCD-studio heeft deze map gemaakt, maar doet niets met git. Maak er zelf een repository van:
        |
        |```bash
        |git init && git add . && git commit -m "Start van fcd-$id, vanuit FCD-basis"
        |gh repo create fcd-$id --public --source . --push
        |```
        |
        """.trimMargin()

    private fun intent(
        id: String,
        title: String,
        owner: String?,
    ): String =
        """
        |# Intent: fcd-$id
        |
        |versie 0.1.0 · status concept · eigenaar ${owner ?: "‹eigenaar›"}
        |
        |$title. Gemaakt vanuit FCD-basis met FCD-studio. Vul de intent in met sim007.
        |
        |## Intent
        |
        |### 1. Persona's en userstories
        |
        |### 2. Waarom (objective)
        |
        |### 3. Meten (key results)
        |
        |### 4. Stappen
        |
        |## Afbakening
        |
        """.trimMargin()

    private val skip = setOf(".git", "node_modules", "target", "dist", ".angular", ".fcd", ".scan", ".DS_Store")

    /** ShowKitchen as a copy, without git and build output. Without a mounted ShowKitchen the folder stays empty. */
    private fun copyShowKitchen(dest: Path) {
        Files.createDirectories(dest)
        val src = showKitchen?.takeIf { Files.isDirectory(it) && Files.list(it).use { s -> s.findAny().isPresent } }
        if (src == null) {
            FcdFolder.write(
                dest.resolve("LEESMIJ.md"),
                "ShowKitchen (sk-bestellen) is niet meegekopieerd: FCD-studio had geen ShowKitchen (SK_DIR). Kopieer hem met de hand.\n",
            )
            return
        }
        Files.walkFileTree(
            src,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(
                    dir: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (dir != src && dir.fileName.toString() in skip) return FileVisitResult.SKIP_SUBTREE
                    Files.createDirectories(dest.resolve(src.relativize(dir).toString()))
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (file.fileName.toString() in skip || !attrs.isRegularFile) return FileVisitResult.CONTINUE
                    Files.copy(file, dest.resolve(src.relativize(file).toString()))
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }
}
