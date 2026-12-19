package com.fcd.studio

import com.fcd.studio.check.Checker
import com.fcd.studio.check.Rules
import com.fcd.studio.diff.FcdDiff
import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.NewGate
import com.fcd.studio.edit.NewStep
import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.Kind
import com.fcd.studio.model.PolicyView
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** U1: sim007 maintains FCD-basis (S1, S2, S3, S8). */
class BasisTest {
    private val checker = Checker()

    private fun view(
        fcd: com.fcd.studio.model.Fcd,
        name: String,
    ) = PolicyView.of(fcd, fcd.find(Kind.Policy, name)!!)

    @Test
    fun `S1 per policy the perspectives, principles, step, gate and norm change in one view`() {
        val fcd = TestKit.fixtureBasis()
        val v = view(fcd, "database-postgresql")
        val edited =
            Edits.putPolicy(
                fcd,
                v.name,
                TestKit.editOf(v).copy(
                    title = "De data staat in PostgreSQL 18",
                    perspectives = listOf("architecture", "security"),
                    principles = listOf("datamodel-first", "secure-by-default"),
                    gate = "deploy",
                    nonNegotiable = true,
                ),
                create = false,
                owned = false,
            )
        val after = view(edited, v.name)
        assertEquals("De data staat in PostgreSQL 18", after.title)
        assertEquals(listOf("architecture", "security"), after.perspectives)
        assertEquals(listOf("deploy"), after.gates)
        assertEquals(listOf("schema-check"), after.steps)
        assertTrue(after.nonNegotiable)
        assertEquals("deploy", edited.find(Kind.Step, "schema-check")!!.text("gate"))
        assertTrue(checker.check(edited, false).ok)
    }

    @Test
    fun `S1 a new policy with a new step and a new gate, and perspectives and principles added and removed`() {
        var fcd = TestKit.fixtureBasis()
        fcd = Edits.putPerspective(fcd, "operations", "Operations", null, create = true)
        fcd = Edits.putPrinciple(fcd, "observability", "Observeerbaar", "Wat draait, is te zien", create = true)
        fcd =
            Edits.putPolicy(
                fcd,
                "logs-central",
                PolicyEdit(
                    title = "De logs staan centraal",
                    principles = listOf("observability"),
                    perspectives = listOf("operations"),
                    newStep = NewStep("log-check", "Logcontrole", "subProduct", after = "secrets"),
                    newGate = NewGate("run", "Draaigate"),
                ),
                create = true,
                owned = false,
            )
        assertTrue(checker.check(fcd, false).ok, checker.check(fcd, false).findings.toString())
        assertEquals(listOf("unit-tests", "schema-check", "secrets", "log-check", "end-to-end-tests"), fcd.pipeline!!.list("steps"))
        assertFailsWith<EditError> { Edits.putPerspective(fcd, "operations", "x", null, create = true) }

        fcd = Edits.deletePerspective(fcd, "operations")
        val findings = checker.check(fcd, false).findings
        assertTrue(findings.any { it.rule == Rules.POLICY_PERSPECTIVE && it.policy == "logs-central" })
        fcd = Edits.deletePolicy(fcd, "logs-central")
        assertNull(fcd.find(Kind.Step, "log-check")!!.text("policy"))
        assertTrue(checker.check(fcd, false).findings.any { it.rule == Rules.STEP_POLICY })
    }

    @Test
    fun `S2 the fixture is right and complete, and every rule finds what is wrong`() {
        val fcd = TestKit.fixtureBasis()
        assertTrue(checker.check(fcd, false).ok)
        var broken =
            Edits.putPolicy(
                fcd,
                "unit-testing",
                TestKit.editOf(view(fcd, "unit-testing")).copy(principles = emptyList(), step = null, gate = null),
                false,
                false,
            )
        broken = broken.put(broken.find(Kind.Policy, "no-secrets")!!.with("perspectives", listOf("bestaat-niet")))
        val rules =
            checker
                .check(broken, false)
                .findings
                .map { it.rule }
                .toSet()
        assertTrue(Rules.POLICY_PRINCIPLE in rules)
        assertTrue(Rules.POLICY_STEP in rules)
        assertTrue(Rules.POLICY_GATE in rules)
        assertTrue(Rules.STEP_POLICY in rules)
        assertTrue(Rules.REFERENCE in rules)
    }

    @Test
    fun `S2 the start content from fcd-policy does not fit the model yet, and the check shows it`() {
        val findings = checker.check(TestKit.startContent(), false).findings
        val rules = findings.map { it.rule }.toSet()
        assertTrue(Rules.VERSION in rules, "geen Factory met versie")
        assertTrue(Rules.POLICY_STEP in rules, "policies zonder stap")
        assertTrue(Rules.POLICY_GATE in rules, "policies zonder gate")
        assertTrue(Rules.STEP_POLICY in rules, "stappen zonder policy")
        assertTrue(findings.any { it.where == "Step/build" })
    }

    @Test
    fun `S3 without a version yet, the version is set when generating`() {
        val kit = TestKit()
        val f = kit.service.folder("basis")
        f.saveConcept(
            com.fcd.studio.model
                .Fcd(
                    f
                        .conceptFcd()
                        .fcd.docs
                        .filterNot { it.kind == Kind.Factory },
                ),
        )
        @Suppress("UNCHECKED_CAST")
        val check = kit.service.changes("basis")["check"] as Map<String, Any?>
        assertTrue(check["ok"] as Boolean, check.toString())
        assertEquals("0.1.0", kit.service.generate("basis", "0.1.0").version)
        assertEquals(
            "fcd-basis",
            FcdYaml
                .parse(Files.readString(kit.basisDir.resolve("fcd/fcd-basis.fcd.yaml")))
                .fcd.factory!!
                .name,
        )
    }

    @Test
    fun `S3 per policy what changes, and generating only when right and complete`() {
        val kit = TestKit()
        val s = kit.service
        // The fixture is published (fcd/), there is no concept yet.
        assertTrue((s.changes("basis")["policies"] as List<*>).isEmpty())
        s.edit("basis") { fcd, owned ->
            Edits.putPolicy(
                fcd,
                "end-to-end-playwright",
                TestKit.editOf(view(fcd, "end-to-end-playwright")).copy(nonNegotiable = true),
                false,
                owned,
            )
        }
        val changes = s.changes("basis")
        assertEquals("1.0.0", changes["currentVersion"])
        @Suppress("UNCHECKED_CAST")
        val policies = changes["policies"] as List<com.fcd.studio.diff.PolicyChange>
        assertEquals(listOf("end-to-end-playwright"), policies.map { it.policy })
        assertEquals(FcdDiff.CHANGED, policies.single().change)
        assertEquals(
            "norm",
            policies
                .single()
                .properties
                .single()
                .property,
        )

        val generated = s.generate("basis", "1.1.0")
        assertTrue("platen/overzichtsplaat-fcd-basis.svg" in generated.files)
        assertTrue("fcd/pipeline-basis.fcd.yaml" in generated.files)
        val published = FcdYaml.parse(Files.readString(kit.basisDir.resolve("fcd/fcd-basis.fcd.yaml"))).fcd
        assertEquals("1.1.0", published.version)
        assertTrue(view(published, "end-to-end-playwright").nonNegotiable)
        assertFalse(Files.exists(kit.basisDir.resolve(".studio/fcd-basis.fcd.yaml")))

        // Not right and complete: FCD-studio does not generate.
        s.edit("basis") { fcd, _ -> Edits.deletePrinciple(fcd, "datamodel-first") }
        assertFailsWith<CheckFails> { s.generate("basis", "1.2.0") }
        assertEquals("1.1.0", FcdYaml.parse(Files.readString(kit.basisDir.resolve("fcd/fcd-basis.fcd.yaml"))).fcd.version)
    }

    @Test
    fun `S3 the version stays the same when the owner says so, and must be semantic versioning`() {
        val s = TestKit().service
        assertEquals("1.0.0", s.generate("basis", "1.0.0").version)
        assertFailsWith<EditError> { s.generate("basis", "1.0") }
    }

    @Test
    fun `S8 the norm is marked in FCD-basis and shown on the Overzichtsplaat`() {
        val kit = TestKit()
        kit.service.generate("basis", "1.0.0")
        val svg = kit.service.plate("basis", "overzichtsplaat-fcd-basis.svg")
        assertTrue(svg.contains(">NORM<"))
        assertTrue(svg.contains("Overzichtsplaat FCD-basis"))
        assertTrue(svg.contains("Elke wijziging heeft unittests"))
        assertFalse(svg.contains("Zonder quality gate"))
        assertFalse(svg.contains("keuze:"))
        assertNotNull(Regex("2 normen").find(svg.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ")))
    }
}
