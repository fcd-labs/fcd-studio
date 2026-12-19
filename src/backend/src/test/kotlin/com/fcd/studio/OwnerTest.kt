package com.fcd.studio

import com.fcd.studio.check.Rules
import com.fcd.studio.diff.FcdDiff
import com.fcd.studio.diff.PolicyChange
import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.model.Explain
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.Kind
import com.fcd.studio.model.PolicyView
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** U2 and U3: the owner makes and maintains his FCD-‹naam› (S4 to S7, S9 to S11). */
class OwnerTest {
    private fun view(
        fcd: Fcd,
        name: String,
    ) = PolicyView.of(fcd, fcd.find(Kind.Policy, name)!!)

    private fun kitWithStartup(): TestKit {
        val kit = TestKit()
        kit.service.create("startup", "FCD-startup", "eigenaar startup")
        return kit
    }

    private fun setCompliance(
        s: StudioService,
        policy: String,
        compliance: String,
        explain: Explain?,
    ) = s.edit("startup") { fcd, owned ->
        Edits.putPolicy(fcd, policy, TestKit.editOf(view(fcd, policy)).copy(compliance = compliance, explanation = explain), false, owned)
    }

    @Suppress("UNCHECKED_CAST")
    private fun findings(state: Map<String, Any?>): List<Map<String, Any?>> =
        (state["check"] as Map<String, Any?>)["findings"] as List<Map<String, Any?>>

    @Test
    fun `S5 the start of the own repo fcd-naam, from FCD-basis`() {
        val kit = kitWithStartup()
        val root = kit.workspace.resolve("fcd-startup")
        listOf(
            "README.md",
            "doc/intent.md",
            "fcd/fcd-startup.fcd.yaml",
            "fcd/pipeline-startup.fcd.yaml",
            "fcd/dashboard-startup.fcd.yaml",
            "platen/.gitkeep",
            "fcd-versies.env",
            "showkitchen/sk-bestellen/README.md",
            "showkitchen/sk-bestellen/fcd/sk-bestellen.fcd.yaml",
            ".studio/fcd-basis.fcd.yaml",
        ).forEach { assertTrue(Files.exists(root.resolve(it)), it) }
        assertFalse(Files.exists(root.resolve("showkitchen/sk-bestellen/.git")), "ShowKitchen zonder .git")
        val fcd = FcdYaml.parse(Files.readString(root.resolve("fcd/fcd-startup.fcd.yaml"))).fcd
        assertEquals("fcd-startup", fcd.factory!!.name)
        assertEquals("0.1.0", fcd.version)
        assertEquals("1.0.0", fcd.basisVersion)
        assertEquals(TestKit.fixtureBasis().names(Kind.Policy), fcd.names(Kind.Policy))
        assertTrue(Files.readString(root.resolve("fcd-versies.env")).contains("FCD_STUDIO_TAG=0.1.0"))
        assertTrue(kit.service.folders().any { it.id == "startup" })
        assertFailsWith<EditError> { kit.service.create("startup", "nog eens", null) }
        assertFailsWith<EditError> { kit.service.create("basis", "FCD-basis", null) }
    }

    @Test
    fun `S6 start with the policies of FCD-basis, comply, explain or not applicable, with an overview`() {
        val kit = kitWithStartup()
        val s = kit.service
        setCompliance(s, "database-postgresql", "not-applicable", Explain("We gebruiken geen database", "eigenaar startup", null))
        // In the place of a policy that is not applicable: an own policy.
        val state =
            s.edit("startup") { fcd, owned ->
                Edits.putPolicy(
                    fcd,
                    "data-in-files",
                    PolicyEdit(
                        title = "De data staat in bestanden",
                        principles = listOf("datamodel-first"),
                        perspectives = listOf("architecture"),
                        step = "schema-check",
                        gate = "code",
                        replaces = "database-postgresql",
                    ),
                    create = true,
                    owned = owned,
                )
            }

        @Suppress("UNCHECKED_CAST")
        val counts = state["counts"] as Map<String, Int>
        assertEquals(5, counts["policies"])
        assertEquals(4, counts["comply"])
        assertEquals(1, counts["notApplicable"])
        // The step moved to the own policy; the policy that is not applicable has no step any more.
        val findings = findings(state)
        assertTrue(findings.any { it["rule"] == Rules.POLICY_STEP && it["policy"] == "database-postgresql" })
        @Suppress("UNCHECKED_CAST")
        val own = (state["policies"] as List<Map<String, Any?>>).first { it["name"] == "data-in-files" }
        assertEquals(true, own["own"])
    }

    @Test
    fun `S7 an explain has a reason and decided by, the end date is required with explain, optional with not applicable`() {
        val s = kitWithStartup().service
        var state = setCompliance(s, "end-to-end-playwright", "explain", Explain("Nog geen omgeving", "eigenaar startup", null))
        assertTrue(findings(state).any { it["rule"] == Rules.EXPLAIN && (it["message"] as String).contains("einddatum") })
        state = setCompliance(s, "end-to-end-playwright", "explain", Explain("Nog geen omgeving", "eigenaar startup", "2027-03-31"))
        assertTrue(findings(state).isEmpty(), findings(state).toString())
        state = setCompliance(s, "end-to-end-playwright", "not-applicable", Explain("Geen frontend", null, null))
        assertTrue(findings(state).any { (it["message"] as String).contains("besloten door") })
        state = setCompliance(s, "end-to-end-playwright", "not-applicable", Explain("Geen frontend", "eigenaar startup", null))
        assertTrue(findings(state).isEmpty())
        val yaml = s.conceptYaml("startup")
        assertTrue(yaml.contains("compliance: not-applicable"))
        assertTrue(yaml.contains("decidedBy: eigenaar startup"))
        // Back to comply: the explain goes.
        state = setCompliance(s, "end-to-end-playwright", "comply", Explain("x", "y", null))
        assertFalse(s.conceptYaml("startup").contains("kind: Explanation"))
    }

    @Test
    fun `S8 the owner changes the norm and puts an explain on a norm, nothing is blocked`() {
        val kit = kitWithStartup()
        val s = kit.service
        setCompliance(s, "unit-testing", "explain", Explain("Eerst een prototype", "eigenaar startup", "2027-01-31"))
        s.edit("startup") { fcd, owned ->
            Edits.putPolicy(
                fcd,
                "database-postgresql",
                TestKit.editOf(view(fcd, "database-postgresql")).copy(nonNegotiable = true),
                false,
                owned,
            )
        }
        @Suppress("UNCHECKED_CAST")
        val counts = s.state("startup")["counts"] as Map<String, Int>
        assertEquals(3, counts["nonNegotiable"])
        assertEquals(1, counts["explainOnNorm"])
        s.generate("startup", "0.2.0")
        val svg = s.plate("startup", "overzichtsplaat-fcd-startup.svg")
        assertTrue(svg.contains(">NORM<") && svg.contains(">EXPLAIN<"))
    }

    @Test
    fun `S9 the Overzichtsplaat and the Checkplaat of FCD-naam, with the not applicable policies folding in and out`() {
        val kit = kitWithStartup()
        val s = kit.service
        setCompliance(s, "database-postgresql", "not-applicable", Explain("We gebruiken geen database", "eigenaar startup", null))
        setCompliance(s, "end-to-end-playwright", "explain", Explain("Nog geen omgeving", "eigenaar startup", "2026-12-01"))
        val g = s.generate("startup", "0.2.0")
        assertTrue("platen/overzichtsplaat-fcd-startup.svg" in g.files)
        assertTrue("platen/checkplaat-fcd-startup.svg" in g.files)
        val overview = s.plate("startup", "overzichtsplaat-fcd-startup.svg")
        assertTrue(overview.contains("Niet van toepassing (1)"))
        assertTrue(overview.contains("id=\"nvt\""))
        assertTrue(overview.contains("besloten door eigenaar startup"))
        val check = s.plate("startup", "checkplaat-fcd-startup.svg")
        assertTrue(check.contains("Checkplaat FCD-startup"))
        assertTrue(check.contains("Elke policy heeft precies één stap"))
        assertTrue(check.contains("voorbij de einddatum"))
        assertTrue(check.contains("gebaseerd op FCD-basis 1.0.0"))
        val published = FcdYaml.parse(Files.readString(kit.workspace.resolve("fcd-startup/fcd/fcd-startup.fcd.yaml"))).fcd
        assertEquals("0.2.0", published.version)
        assertEquals("1.0.0", published.basisVersion)
    }

    @Test
    fun `S10 the owner maintains his FCD-naam himself, without FCD-basis in his FCD-studio`() {
        val kit = kitWithStartup()
        // The owner's own FCD-studio: only his workspace, no FCD-basis.
        val own = StudioService(null, kit.workspace, null, kit.versions, kit.clock)
        assertEquals(listOf("startup"), own.folders().map { it.id })
        own.edit("startup") { fcd, owned ->
            Edits.putPolicy(
                fcd,
                "no-secrets",
                TestKit.editOf(view(fcd, "no-secrets")).copy(title = "Geen geheimen, ook niet in de tests"),
                false,
                owned,
            )
        }
        assertEquals("0.1.1", own.generate("startup", "0.1.1").version)
        assertTrue(own.export("startup").contains("Geen geheimen, ook niet in de tests"))
        assertFailsWith<EditError> { own.create("ander", "FCD-ander", null) }
    }

    @Test
    fun `S4 the owner exports only the difference with FCD-basis, sim007 chooses per policy what he takes over`() {
        val kit = kitWithStartup()
        val s = kit.service
        setCompliance(s, "database-postgresql", "not-applicable", Explain("Geen database", "eigenaar startup", null))
        s.edit("startup") { fcd, owned ->
            var f =
                Edits.putPolicy(
                    fcd,
                    "no-secrets",
                    TestKit.editOf(view(fcd, "no-secrets")).copy(title = "Geen geheimen in code en config"),
                    false,
                    owned,
                )
            f = Edits.putPerspective(f, "operations", "Operations", null, create = true)
            Edits.putPolicy(
                f,
                "logs-central",
                PolicyEdit(
                    "De logs staan centraal",
                    listOf("secure-by-default"),
                    listOf("operations"),
                    newStep =
                        com.fcd.studio.edit
                            .NewStep("log-check", "Logcontrole"),
                    gate = "deploy",
                ),
                create = true,
                owned = owned,
            )
        }
        val export = s.export("startup")
        val exported = FcdYaml.parse(export).fcd
        assertEquals(
            setOf("no-secrets", "logs-central"),
            exported.names(Kind.Policy),
            "eigen en gewijzigde policies; niet van toepassing is geen verschil",
        )
        assertTrue(exported.of(Kind.Explanation).isEmpty())
        assertFalse(export.contains("compliance"))

        @Suppress("UNCHECKED_CAST")
        val preview = s.importPreview("basis", export)["policies"] as List<PolicyChange>
        assertEquals(mapOf("no-secrets" to FcdDiff.CHANGED, "logs-central" to FcdDiff.ADDED), preview.associate { it.policy to it.change })

        val state = s.importApply("basis", export, accept = listOf("logs-central"), remove = emptyList())
        @Suppress("UNCHECKED_CAST")
        assertTrue((state["check"] as Map<String, Any?>)["ok"] as Boolean, state["check"].toString())
        val basis = s.folder("basis").conceptFcd().fcd
        assertEquals("Geen geheimen in de code", basis.find(Kind.Policy, "no-secrets")!!.title, "niet overgenomen")
        assertEquals(listOf("log-check"), view(basis, "logs-central").steps)
        assertTrue(basis.find(Kind.Perspective, "operations") != null)
        // A new version of fcd-basis.fcd.yaml, through S2 and S3.
        assertEquals("1.1.0", s.generate("basis", "1.1.0").version)
        assertFailsWith<EditError> { s.importPreview("startup", export) }
    }

    @Test
    fun `S11 a new FCD-basis is imported per policy, the explains of the owner stay and the basis version is recorded`() {
        val kit = kitWithStartup()
        val s = kit.service
        setCompliance(s, "end-to-end-playwright", "explain", Explain("Nog geen omgeving", "eigenaar startup", "2027-03-31"))
        val next = TestKit.nextBasisText()

        @Suppress("UNCHECKED_CAST")
        val preview = s.importPreview("startup", next)
        assertEquals("1.1.0", preview["sourceVersion"])
        @Suppress("UNCHECKED_CAST")
        val changes = (preview["policies"] as List<PolicyChange>).associate { it.policy to it.change }
        assertEquals(
            mapOf("end-to-end-playwright" to FcdDiff.CHANGED, "licenses" to FcdDiff.ADDED, "database-postgresql" to FcdDiff.REMOVED),
            changes,
        )

        val state =
            s.importApply(
                "startup",
                next,
                accept = listOf("end-to-end-playwright", "licenses"),
                remove = listOf("database-postgresql"),
            )
        @Suppress("UNCHECKED_CAST")
        assertTrue((state["check"] as Map<String, Any?>)["ok"] as Boolean, state["check"].toString())
        val fcd = s.folder("startup").conceptFcd().fcd
        assertEquals("1.1.0", fcd.basisVersion)
        val e2e = view(fcd, "end-to-end-playwright")
        assertEquals("End-to-end testen met Playwright, op elke omgeving", e2e.title)
        assertEquals("explain", e2e.compliance)
        assertEquals("Nog geen omgeving", e2e.explanation!!.reason)
        assertNull(fcd.find(Kind.Policy, "database-postgresql"))
        assertEquals(listOf("sbom"), view(fcd, "licenses").steps)
        assertTrue(Files.readString(kit.workspace.resolve("fcd-startup/.studio/fcd-basis.fcd.yaml")).contains("version: 1.1.0"))
        // Then through S9.
        assertEquals("0.2.0", s.generate("startup", "0.2.0").version)
        assertFailsWith<EditError> { s.importPreview("startup", s.export("startup")) }
    }
}
