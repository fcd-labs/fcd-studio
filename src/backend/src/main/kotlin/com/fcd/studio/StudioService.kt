package com.fcd.studio

import com.fcd.studio.check.CheckResult
import com.fcd.studio.check.Checker
import com.fcd.studio.check.Rules
import com.fcd.studio.check.isSemver
import com.fcd.studio.diff.FcdDiff
import com.fcd.studio.diff.PolicyDiff
import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.Removal
import com.fcd.studio.exchange.Exchange
import com.fcd.studio.generate.CheckPlate
import com.fcd.studio.generate.OverviewPlate
import com.fcd.studio.model.Compliance
import com.fcd.studio.model.Doc
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.Kind
import com.fcd.studio.model.Order
import com.fcd.studio.model.PolicyView
import com.fcd.studio.store.FcdFolder
import com.fcd.studio.store.FcdVersions
import com.fcd.studio.store.Practical
import com.fcd.studio.store.StartRepo
import java.nio.file.Files
import java.nio.file.Path
import java.time.Clock
import java.time.LocalDate

class NotFound(
    message: String,
) : Exception(message)

/** Generating is refused (422): the policies are not right and complete (S2). */
class CheckFails(
    val result: CheckResult,
) : Exception("FCD-studio genereert niet: ${result.findings.size} bevinding(en). De policies moeten juist en volledig zijn.")

data class Generated(
    val version: String,
    val files: List<String>,
)

/**
 * FCD-studio on a FCD-basis folder and a workspace with FCD-‹naam› folders. Does nothing with git:
 * the owner commits and pushes.
 */
class StudioService(
    private val basisDir: Path?,
    private val workspace: Path?,
    showKitchen: Path?,
    private val versions: FcdVersions,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val checker: Checker = Checker(),
) {
    private val lock = Any()
    private val starter = workspace?.let { StartRepo(it, showKitchen, versions) }

    // ---------------------------------------------------------------- which FCDs

    fun folders(): List<FcdFolder> {
        val out = mutableListOf<FcdFolder>()
        basisDir?.takeIf { Files.isDirectory(it) }?.let { out += FcdFolder(it, FcdFolder.BASIS) }
        workspace?.takeIf { Files.isDirectory(it) }?.let { ws ->
            Files
                .list(ws)
                .use { s ->
                    s
                        .filter { Files.isDirectory(it) }
                        .map { it.fileName.toString() }
                        .filter { it.startsWith("fcd-") && it != "fcd-basis" }
                        .sorted()
                        .toList()
                }.forEach { dir ->
                    val folder = FcdFolder(ws.resolve(dir), dir.removePrefix("fcd-"))
                    // Only a FCD-‹naam› in the layout of the intent: the way of working and the recorded versions.
                    if (Files.isRegularFile(folder.published) && Files.isRegularFile(folder.root.resolve("fcd-versies.env"))) out += folder
                }
        }
        return out
    }

    fun folder(id: String): FcdFolder = folders().firstOrNull { it.id == id } ?: throw NotFound("FCD '$id' bestaat niet")

    fun list(): List<Map<String, Any?>> =
        folders().map { f ->
            val fcd = f.conceptFcd().fcd
            linkedMapOf(
                "id" to f.id,
                "name" to f.fcdName,
                "title" to (fcd.factory?.title ?: if (f.owned) "FCD-${f.id}" else "FCD-basis"),
                "owned" to f.owned,
                "version" to f.publishedFcd()?.fcd?.version,
                "basisVersion" to fcd.basisVersion,
            )
        }

    // ---------------------------------------------------------------- state (S1, S2, S6)

    /** The check of what will be generated: the version is chosen when generating, so it counts as set. */
    fun check(f: FcdFolder): CheckResult {
        val parsed = f.conceptFcd()
        return checker.check(withVersion(f, parsed.fcd), f.owned, parsed.unreadable)
    }

    private fun withVersion(
        f: FcdFolder,
        fcd: Fcd,
    ): Fcd {
        val factory = fcd.factory
        return Edits.putFactory(fcd, factory?.name ?: f.fcdName, factory?.title, fcd.version ?: "0.1.0", factory?.text("owner"))
    }

    /** A preview of the Overzichtsplaat from the concept, also when it is not right and complete; not written (S3, S9). */
    fun preview(id: String): String {
        val f = folder(id)
        val fcd = f.conceptFcd().fcd
        val check = check(f)
        val title = fcd.factory?.title ?: f.fcdName
        val heading = if (f.owned) "Overzichtsplaat $title" else "Overzichtsplaat FCD-basis"
        val source = "voorbeeld uit het concept, niet gegenereerd  ·  ${fcd.version?.let { "vorige versie $it" } ?: "nog geen versie"}"
        return OverviewPlate(fcd, heading, source, f.owned, check.findings).render()
    }

    fun state(id: String): Map<String, Any?> {
        val f = folder(id)
        val parsed = f.conceptFcd()
        val fcd = parsed.fcd
        val check = check(f)
        val basis = if (f.owned) f.basisCopyFcd() else null
        val basisNames = basis?.names(Kind.Policy)
        val views = PolicyView.all(fcd)
        val may = mayRemovePolicy(f)

        fun usedBy(d: Doc) = Removal.blocked(fcd, d, may)
        return linkedMapOf(
            "id" to f.id,
            "name" to f.fcdName,
            "file" to "fcd/${f.fileName}",
            "owned" to f.owned,
            "factory" to
                fcd.factory?.let {
                    linkedMapOf(
                        "name" to it.name,
                        "title" to it.title,
                        "version" to it.text("version"),
                        "basisVersion" to it.text("basisVersion"),
                        "owner" to it.text("owner"),
                    )
                },
            "publishedVersion" to f.publishedFcd()?.fcd?.version,
            "hasConcept" to f.hasConcept(),
            "perspectives" to
                fcd.of(Kind.Perspective).map {
                    mapOf("name" to it.name, "title" to it.title, "description" to it.text("description"), "usedBy" to usedBy(it))
                },
            "principles" to
                fcd.of(Kind.Principle).map {
                    mapOf("name" to it.name, "title" to it.title, "statement" to it.text("statement"), "usedBy" to usedBy(it))
                },
            "gates" to
                Order.gates(fcd).map {
                    mapOf(
                        "name" to it.name,
                        "title" to it.title,
                        "policies" to Order.policies(fcd, it),
                        "legacy" to (it.list("beforeSteps").isNotEmpty() || it.text("approver") != null),
                        "usedBy" to usedBy(it),
                    )
                },
            "production" to fcd.production(),
            "orderSet" to Order.explicit(fcd),
            "steps" to
                fcd.stepsInOrder().map {
                    mapOf(
                        "name" to it.name,
                        "title" to it.title,
                        "policy" to it.text("policy"),
                        "gate" to it.text("gate"),
                        "backlog" to (it.text("status") == "backlog"),
                        "level" to it.text("level"),
                        "usedBy" to usedBy(it),
                    )
                },
            "policies" to
                views.map { v ->
                    linkedMapOf(
                        "name" to v.name,
                        "title" to v.title,
                        "principles" to v.principles,
                        "perspectives" to v.perspectives,
                        "steps" to v.steps,
                        "gates" to v.gates,
                        "production" to v.production,
                        "nonNegotiable" to v.nonNegotiable,
                        "manual" to v.manual,
                        "approver" to v.approver,
                        "compliance" to v.compliance,
                        "explanation" to v.explanation,
                        "replaces" to v.replaces,
                        "own" to (basisNames != null && v.name !in basisNames),
                        "usedBy" to fcd.find(Kind.Policy, v.name)?.let { usedBy(it) },
                    )
                },
            "counts" to counts(views),
            "check" to check.view(),
            "rules" to Rules.DESCRIPTIONS,
            "plates" to f.plateFiles(),
        )
    }

    private fun counts(views: List<PolicyView>): Map<String, Int> =
        linkedMapOf(
            "policies" to views.size,
            "comply" to views.count { it.compliance == Compliance.COMPLY.wire },
            "explain" to views.count { it.compliance == Compliance.EXPLAIN.wire },
            "notApplicable" to views.count { it.compliance == Compliance.NOT_APPLICABLE.wire },
            "nonNegotiable" to views.count { it.nonNegotiable },
            "explainOnNorm" to views.count { it.nonNegotiable && it.compliance != Compliance.COMPLY.wire },
        )

    /** Every edit goes to the concept; the check runs afterwards and never stops the edit. */
    fun edit(
        id: String,
        change: (Fcd, Boolean) -> Fcd,
    ): Map<String, Any?> =
        synchronized(lock) {
            val f = folder(id)
            f.saveConcept(change(f.conceptFcd().fcd, f.owned))
            state(id)
        }

    /** Which policies may be removed: in a FCD-‹naam› only own ones. Without the copy of FCD-basis that is unknown: none. */
    private fun mayRemovePolicy(f: FcdFolder): (String) -> Boolean {
        if (!f.owned) return { true }
        val basis = f.basisCopyFcd()?.names(Kind.Policy) ?: return { false }
        return { it !in basis }
    }

    /** Removes one or more of one kind: all of them, or nothing when one is still in use. Checked and written in one lock. */
    fun remove(
        id: String,
        kind: Kind,
        names: List<String>,
    ): Map<String, Any?> =
        synchronized(lock) {
            val may = mayRemovePolicy(folder(id))
            edit(id) { fcd, _ -> Removal.remove(fcd, kind, names, may) }
        }

    /** F12: in a FCD-‹naam› only an own policy gets another name; a policy of FCD-basis keeps its name (S4, S11). */
    fun renamePolicy(
        id: String,
        from: String,
        to: String,
    ): Map<String, Any?> {
        val f = folder(id)
        if (f.owned && f.basisCopyFcd()?.find(Kind.Policy, from) != null) {
            throw EditError("policy '$from' komt uit FCD-basis: alleen een eigen policy krijgt een andere naam")
        }
        return edit(id) { fcd, _ -> Edits.renamePolicy(fcd, from, to) }
    }

    fun conceptYaml(id: String): String {
        val f = folder(id)
        return FcdYaml.write(f.conceptFcd().fcd, f.fileName)
    }

    fun practical(id: String): Map<String, String?> {
        val f = folder(id)
        return mapOf("pipeline" to FcdFolder.read(f.pipelineFile), "dashboard" to FcdFolder.read(f.dashboardFile))
    }

    // ---------------------------------------------------------------- generate (S3, S9)

    /** S3: per policy what changes with respect to the previous version (the published file). */
    fun changes(id: String): Map<String, Any?> {
        val f = folder(id)
        val before = f.publishedFcd()?.fcd ?: Fcd(emptyList())
        val after = f.conceptFcd().fcd
        val diff = PolicyDiff.compare(before, after)
        return linkedMapOf(
            "currentVersion" to before.version,
            "conceptVersion" to after.version,
            "policies" to diff.policies,
            "other" to diff.other,
            "counts" to diff.counts(),
            "check" to check(f).view(),
        )
    }

    fun generate(
        id: String,
        version: String,
    ): Generated =
        synchronized(lock) {
            val f = folder(id)
            if (!isSemver(version)) throw EditError("de versie '$version' is geen semantic versioning (x.y.z)")
            var fcd = f.conceptFcd().fcd
            val factory = fcd.factory
            fcd = Edits.putFactory(fcd, factory?.name ?: f.fcdName, factory?.title, version, factory?.text("owner"))
            val check = checker.check(fcd, f.owned, f.conceptFcd().unreadable)
            if (!check.ok) throw CheckFails(check)
            val files = mutableListOf<String>()
            FcdFolder.write(f.published, FcdYaml.write(fcd, f.fileName))
            files += "fcd/${f.fileName}"
            val title = fcd.factory?.title ?: f.fcdName
            if (!Files.exists(f.pipelineFile)) {
                FcdFolder.write(f.pipelineFile, Practical.pipeline(f.id))
                files += "fcd/${f.pipelineFile.fileName}"
            }
            if (!Files.exists(f.dashboardFile)) {
                FcdFolder.write(f.dashboardFile, Practical.dashboard(f.id, title, versions.dashboard))
                files += "fcd/${f.dashboardFile.fileName}"
            }
            val published = FcdYaml.parse(FcdYaml.write(fcd, f.fileName)).fcd
            val heading = if (f.owned) "Overzichtsplaat $title" else "Overzichtsplaat FCD-basis"
            val basisPart = published.basisVersion?.let { "  ·  gebaseerd op FCD-basis $it" } ?: ""
            val source = "versie $version  ·  gegenereerd uit ${f.fileName}$basisPart"
            val overview = "overzichtsplaat-${f.fcdName}.svg"
            FcdFolder.write(f.plates.resolve(overview), OverviewPlate(published, heading, source, f.owned).render())
            files += "platen/$overview"
            if (f.owned) {
                val basisDiff = f.basisCopyFcd()?.let { PolicyDiff.compare(it, published, PolicyDiff.OWNER_PROPERTIES) }
                val checkplate = "checkplaat-${f.fcdName}.svg"
                val today = LocalDate.now(clock)
                FcdFolder.write(
                    f.plates.resolve(checkplate),
                    CheckPlate(published, "Checkplaat $title", "$source  ·  $today", basisDiff, today).render(),
                )
                files += "platen/$checkplate"
            }
            f.dropConcept()
            Generated(version, files)
        }

    fun plate(
        id: String,
        file: String,
    ): String {
        val f = folder(id)
        if (file !in f.plateFiles()) throw NotFound("plaat '$file' bestaat niet")
        return Files.readString(f.plates.resolve(file))
    }

    // ---------------------------------------------------------------- own repo (S5)

    fun create(
        id: String,
        title: String,
        owner: String?,
    ): Map<String, Any?> =
        synchronized(lock) {
            val s = starter ?: throw EditError("FCD-studio heeft geen werkmap (WORKSPACE_DIR) voor een eigen repo")
            com.fcd.studio.edit
                .requireName(id, "naam")
            val basis = folders().firstOrNull { !it.owned } ?: throw EditError("FCD-studio heeft geen FCD-basis (BASIS_DIR)")
            s.create(basis, id, title, owner)
            state(id)
        }

    // ---------------------------------------------------------------- import and export (S4, S11)

    /** S4: the export of a FCD-‹naam›: only the difference with FCD-basis, no explains. */
    fun export(id: String): String {
        val f = folder(id)
        if (!f.owned) throw EditError("FCD-basis exporteert niet; een eigenaar exporteert zijn FCD-‹naam›")
        val basis =
            f.basisCopyFcd() ?: throw EditError("${f.fcdName} weet niet op welke FCD-basis hij gebaseerd is (.studio/fcd-basis.fcd.yaml)")
        return FcdYaml.write(Exchange.export(f.conceptFcd().fcd, basis), "${f.fcdName}-export.fcd.yaml")
    }

    private fun parseUpload(text: String): Fcd {
        val parsed = FcdYaml.parse(text)
        if (parsed.unreadable.isNotEmpty()) throw EditError("het bestand is niet te lezen: ${parsed.unreadable.first().message}")
        return parsed.fcd
    }

    /** S4 (into FCD-basis) or S11 (a new FCD-basis into a FCD-‹naam›): per policy the difference. */
    fun importPreview(
        id: String,
        text: String,
    ): Map<String, Any?> {
        val f = folder(id)
        val source = parseUpload(text)
        val target = f.conceptFcd().fcd
        val preview =
            if (f.owned) {
                requireBasis(source)
                Exchange.previewBasis(target, source, f.basisCopyFcd())
            } else {
                requireExport(source)
                Exchange.previewExport(target, source)
            }
        return linkedMapOf(
            "kind" to if (f.owned) "basis" else "export",
            "source" to preview.source,
            "sourceVersion" to preview.sourceVersion,
            "currentBasisVersion" to if (f.owned) target.basisVersion else null,
            "policies" to preview.policies,
        )
    }

    fun importApply(
        id: String,
        text: String,
        accept: List<String>,
        remove: List<String>,
    ): Map<String, Any?> =
        synchronized(lock) {
            val f = folder(id)
            val source = parseUpload(text)
            var target = f.conceptFcd().fcd
            if (f.owned) requireBasis(source) else requireExport(source)
            target = Exchange.apply(target, source, accept, if (f.owned) remove else emptyList(), f.owned)
            if (f.owned) {
                // S11: the FCD-‹naam› records on which version of fcd-basis.fcd.yaml it is based.
                val factory = target.factory
                target =
                    Edits.putFactory(
                        target,
                        factory?.name ?: f.fcdName,
                        factory?.title,
                        factory?.text("version"),
                        factory?.text("owner"),
                        source.version,
                    )
                FcdFolder.write(f.basisCopy, text)
            }
            f.saveConcept(target)
            state(id)
        }

    private fun requireBasis(source: Fcd) {
        val factory = source.factory
        if (factory?.name != "fcd-basis") throw EditError("dit is geen fcd-basis.fcd.yaml (Factory fcd-basis ontbreekt)")
        if (!isSemver(factory.text("version"))) throw EditError("deze fcd-basis.fcd.yaml heeft geen versie")
    }

    private fun requireExport(source: Fcd) {
        val name = source.factory?.name
        if (name == null || name == "fcd-basis") throw EditError("dit is geen export van een FCD-‹naam› (Factory ontbreekt)")
        if (source.of(Kind.Explanation).isNotEmpty()) throw EditError("een export bevat geen explains")
    }

    /** For the Checkplaat and tests: the difference of a FCD-‹naam› with its FCD-basis. */
    fun basisDiff(id: String): FcdDiff? {
        val f = folder(id)
        return f.basisCopyFcd()?.let { PolicyDiff.compare(it, f.conceptFcd().fcd, PolicyDiff.OWNER_PROPERTIES) }
    }
}
