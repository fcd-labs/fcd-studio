package com.fcd.studio

import com.fcd.studio.check.Checker
import com.fcd.studio.check.Rules
import com.fcd.studio.diff.FcdDiff
import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.NewGate
import com.fcd.studio.edit.NewStep
import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.generate.OverviewPlate
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.Kind
import com.fcd.studio.model.Order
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
    fun `F9 a policy that is saved keeps its place in its gate, and goes to the end of another gate`() {
        // An explicit order: the pipeline follows the order of the policies.
        var fcd = Edits.movePolicy(TestKit.fixtureBasis(), "database-postgresql", up = true)
        val policies = { gate: String -> fcd.find(Kind.QualityGate, gate)!!.list("policies") }
        val save = { change: (PolicyEdit) -> PolicyEdit ->
            val edit = change(TestKit.editOf(view(fcd, "database-postgresql")))
            fcd = Edits.putPolicy(fcd, "database-postgresql", edit, create = false, owned = false)
        }
        assertEquals(listOf("database-postgresql", "unit-testing"), policies("code"))

        save { it.copy(title = "De data staat in PostgreSQL 18") }
        assertEquals(listOf("database-postgresql", "unit-testing"), policies("code"))

        val before = policies("deploy")
        save { it.copy(gate = "deploy") }
        assertEquals(listOf("unit-testing"), policies("code"))
        assertEquals(before + "database-postgresql", policies("deploy"))
    }

    /** The policy holds in production, after the last gate; everything else stays as it is. */
    private fun inProduction(
        fcd: com.fcd.studio.model.Fcd,
        name: String,
    ) = Edits.putPolicy(
        fcd,
        name,
        TestKit.editOf(view(fcd, name)).copy(gate = null, production = true),
        create = false,
        owned = false,
    )

    @Test
    fun `a policy that holds in production has no gate, and its step comes after those of the last gate`() {
        var fcd = inProduction(TestKit.fixtureBasis(), "unit-testing")
        fcd = FcdYaml.parse(FcdYaml.write(fcd, "fcd-basis.fcd.yaml")).fcd
        assertEquals(listOf("unit-testing"), fcd.production())
        assertTrue(fcd.of(Kind.QualityGate).none { "unit-testing" in it.list("policies") })
        assertNull(fcd.find(Kind.Step, "unit-tests")!!.text("gate"))
        assertEquals("unit-tests", fcd.pipeline!!.list("steps").last())
        assertTrue(checker.check(fcd, false).ok, checker.check(fcd, false).findings.toString())

        // The order within production, also after saving; another name follows, and a removed policy is gone.
        fcd = inProduction(fcd, "no-secrets")
        fcd = Edits.movePolicy(fcd, "no-secrets", up = true)
        assertEquals(listOf("no-secrets", "unit-testing"), inProduction(fcd, "no-secrets").production())
        assertEquals(listOf("no-secrets", "units"), Edits.renamePolicy(fcd, "unit-testing", "units").production())
        assertEquals(listOf("unit-testing"), Edits.deletePolicy(fcd, "no-secrets").production())

        // Back to a gate: production is empty again, and not in the file.
        fcd = Edits.deletePolicy(fcd, "no-secrets")
        val back = TestKit.editOf(view(fcd, "unit-testing")).copy(gate = "code", production = false)
        fcd = Edits.putPolicy(fcd, "unit-testing", back, create = false, owned = false)
        assertEquals(listOf("code"), view(fcd, "unit-testing").gates)
        assertFalse(FcdYaml.write(fcd, "fcd-basis.fcd.yaml").contains("production"))
    }

    @Test
    fun `a policy has a gate or holds in production, not both and not neither`() {
        val fcd = TestKit.fixtureBasis()
        val both = TestKit.editOf(view(fcd, "unit-testing")).copy(production = true)
        assertFailsWith<EditError> { Edits.putPolicy(fcd, "unit-testing", both, create = false, owned = false) }
        val gateRule = { f: com.fcd.studio.model.Fcd -> checker.check(f, false).findings.filter { it.rule == Rules.POLICY_GATE } }
        val written = fcd.put(fcd.pipeline!!.with("production", listOf("unit-testing")))
        assertEquals(listOf("unit-testing"), gateRule(written).map { it.policy })
        val neither = both.copy(gate = null, production = false)
        assertEquals(1, gateRule(Edits.putPolicy(fcd, "unit-testing", neither, create = false, owned = false)).size)
        val unknown = fcd.put(fcd.pipeline!!.with("production", listOf("nope")))
        assertTrue(checker.check(unknown, false).findings.any { it.rule == Rules.REFERENCE })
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
    fun `S1 Gegevens, a gate is added, renamed and removed, and its policies then have no gate`() {
        var fcd = TestKit.fixtureBasis()
        fcd = Edits.putGate(fcd, "run", "Draaigate", create = true)
        assertEquals(emptyList(), fcd.find(Kind.QualityGate, "run")!!.list("policies"))
        assertTrue(checker.check(fcd, false).ok, checker.check(fcd, false).findings.toString())
        assertFailsWith<EditError> { Edits.putGate(fcd, "run", "x", create = true) }
        assertFailsWith<EditError> { Edits.putGate(fcd, "nope", "x", create = false) }

        fcd = Edits.putGate(fcd, "code", "Codegate (lint en unit)", create = false)
        val code = fcd.find(Kind.QualityGate, "code")!!
        assertEquals("Codegate (lint en unit)", code.title)
        assertTrue(code.list("policies").contains("unit-testing"))

        fcd = Edits.deleteGate(fcd, "code")
        assertNull(fcd.find(Kind.QualityGate, "code"))
        assertTrue(fcd.of(Kind.Step).none { it.text("gate") == "code" })
        val findings = checker.check(fcd, false).findings
        assertTrue(findings.any { it.rule == Rules.POLICY_GATE && it.policy == "unit-testing" }, findings.toString())
        assertTrue(findings.none { it.rule == Rules.REFERENCE }, findings.toString())
    }

    @Test
    fun `F12 and F14 steps as master data, and a policy and a step get another name`() {
        var fcd = TestKit.fixtureBasis()

        fun written(f: com.fcd.studio.model.Fcd) = FcdYaml.parse(FcdYaml.write(f, "fcd-basis.fcd.yaml")).fcd

        // A new step goes to the end of the pipeline; to the backlog and back.
        fcd = written(Edits.putStep(fcd, "smoke-test", "Smoketest", "subProduct", backlog = false, create = true))
        assertEquals("smoke-test", fcd.pipeline!!.list("steps").last())
        assertFailsWith<EditError> { Edits.putStep(fcd, "smoke-test", null, null, false, create = true) }
        fcd = written(Edits.putStep(fcd, "smoke-test", "Smoketest", "container", backlog = true, create = false))
        assertTrue("smoke-test" !in fcd.pipeline!!.list("steps"))
        assertTrue("smoke-test" in fcd.pipeline!!.list("backlog"))
        assertEquals("backlog", fcd.find(Kind.Step, "smoke-test")!!.text("status"))
        assertEquals("container", fcd.find(Kind.Step, "smoke-test")!!.text("level"))

        // Another name for a step: the pipeline follows; the policy keeps its step.
        fcd = written(Edits.renameStep(fcd, "unit-tests", "unit-test-run"))
        assertTrue("unit-test-run" in fcd.pipeline!!.list("steps"))
        assertEquals("unit-testing", fcd.find(Kind.Step, "unit-test-run")!!.text("policy"))
        assertEquals(listOf("unit-test-run"), PolicyView.of(fcd, fcd.find(Kind.Policy, "unit-testing")!!).steps)

        // Another name for a policy: step, gate and explain follow.
        fcd = written(Edits.renamePolicy(fcd, "unit-testing", "unit-tests-green"))
        assertNull(fcd.find(Kind.Policy, "unit-testing"))
        assertEquals("unit-tests-green", fcd.find(Kind.Step, "unit-test-run")!!.text("policy"))
        assertTrue("unit-tests-green" in fcd.find(Kind.QualityGate, "code")!!.list("policies"))
        assertFailsWith<EditError> { Edits.renamePolicy(fcd, "unit-tests-green", "Geen Kebab") }

        // A removed step leaves its policy without a step: a finding.
        fcd = written(Edits.deleteStep(Edits.deleteStep(fcd, "smoke-test"), "unit-test-run"))
        assertTrue("unit-test-run" !in fcd.pipeline!!.list("steps"))
        assertTrue(checker.check(fcd, false).findings.any { it.rule == Rules.POLICY_STEP && it.policy == "unit-tests-green" })
    }

    @Test
    fun `F10 a manual policy says who checks, and a gate is a group of policies`() {
        var fcd = TestKit.fixtureBasis()

        fun written(f: com.fcd.studio.model.Fcd) = FcdYaml.parse(FcdYaml.write(f, "fcd-basis.fcd.yaml")).fcd

        fun manual(
            f: com.fcd.studio.model.Fcd,
            approver: String?,
        ): com.fcd.studio.model.Fcd {
            val v = PolicyView.of(f, f.find(Kind.Policy, "unit-testing")!!)
            val edit =
                PolicyEdit(v.title, v.principles, v.perspectives, v.step, gate = v.gate, manual = true, approver = approver)
            return written(Edits.putPolicy(f, "unit-testing", edit, create = false, owned = false))
        }

        // Manual without a role: a finding that blocks. With a role: right and complete.
        var check = checker.check(manual(fcd, null), false)
        assertFalse(check.ok)
        assertTrue(check.findings.any { it.rule == Rules.POLICY_MANUAL && it.policy == "unit-testing" })
        fcd = manual(fcd, "tester")
        assertTrue(checker.check(fcd, false).ok)
        val p = fcd.find(Kind.Policy, "unit-testing")!!
        assertTrue(p.bool("manual"))
        assertEquals("tester", p.text("approver"))
        assertTrue(OverviewPlate(fcd, "FCD-basis", "test", false).render().contains("HANDMATIG · tester"))
        assertTrue(OverviewPlate(fcd, "FCD-basis", "test", false).render().contains("class=\"fcd-icoon\""))

        // A gate without policies: a finding that does not block.
        fcd = written(Edits.putGate(fcd, "empty", "Lege gate", create = true))
        check = checker.check(fcd, false)
        assertTrue(check.ok)
        assertTrue(check.findings.any { it.rule == Rules.GATE && !it.blocking && it.where == "QualityGate/empty" })

        // A gate of a human from before F10: reported, not blocking; converting moves the role to its policies.
        val deploy = fcd.find(Kind.QualityGate, "deploy")!!
        fcd = written(fcd.put(deploy.with("approver", "product owner")))
        check = checker.check(fcd, false)
        assertTrue(check.ok)
        assertTrue(check.findings.any { it.rule == Rules.GATE && it.where == "QualityGate/deploy" })
        fcd = written(Edits.convertGate(fcd, "deploy"))
        assertNull(fcd.find(Kind.QualityGate, "deploy")!!.text("approver"))
        fcd.find(Kind.QualityGate, "deploy")!!.list("policies").forEach {
            assertEquals("product owner", fcd.find(Kind.Policy, it)!!.text("approver"))
            assertTrue(fcd.find(Kind.Policy, it)!!.bool("manual"))
        }
        assertFalse(checker.check(fcd, false).findings.any { it.where == "QualityGate/deploy" })
    }

    @Test
    fun `F9 the order of gates and policies is set, and the pipeline follows`() {
        var fcd = TestKit.fixtureBasis()

        fun written(f: com.fcd.studio.model.Fcd) = FcdYaml.parse(FcdYaml.write(f, "fcd-basis.fcd.yaml")).fcd

        // Derived as long as nobody set an order: gates by their first step, policies by their step.
        assertFalse(Order.explicit(fcd))
        assertEquals(listOf("code", "deploy"), Order.gates(fcd).map { it.name })
        assertEquals(listOf("unit-testing", "database-postgresql"), Order.policies(fcd, fcd.find(Kind.QualityGate, "code")!!))

        fcd = written(Edits.moveGate(fcd, "deploy", up = true))
        assertTrue(Order.explicit(fcd))
        assertEquals(listOf("deploy", "code"), fcd.pipeline!!.list("gates"))
        assertEquals(listOf("secrets", "end-to-end-tests", "unit-tests", "schema-check"), fcd.pipeline!!.list("steps"))

        fcd = written(Edits.movePolicy(fcd, "end-to-end-playwright", up = true))
        assertEquals(listOf("end-to-end-playwright", "no-secrets"), fcd.find(Kind.QualityGate, "deploy")!!.list("policies"))
        assertEquals(listOf("end-to-end-tests", "secrets", "unit-tests", "schema-check"), fcd.pipeline!!.list("steps"))
        assertEquals(listOf("end-to-end-tests", "secrets"), fcd.find(Kind.QualityGate, "deploy")!!.list("afterSteps"))

        // The first stays first, the last stays last.
        assertEquals(fcd.pipeline!!.list("gates"), written(Edits.moveGate(fcd, "deploy", up = true)).pipeline!!.list("gates"))
        assertEquals(fcd.pipeline!!.list("gates"), written(Edits.moveGate(fcd, "code", up = false)).pipeline!!.list("gates"))
        assertTrue(checker.check(fcd, false).ok, checker.check(fcd, false).findings.toString())

        // A removed gate drops out of the order; a new one comes last.
        fcd = written(Edits.putGate(Edits.deleteGate(fcd, "code"), "run", "Draaigate", create = true))
        assertEquals(listOf("deploy", "run"), fcd.pipeline!!.list("gates"))
        assertFailsWith<EditError> { Edits.movePolicy(fcd, "unit-testing", up = true) }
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
    fun `S3 a preview of the Overzichtsplaat, also with findings, shows what is wrong and writes nothing`() {
        val kit = TestKit()
        val f = kit.service.folder("basis")
        f.saveConcept(TestKit.startContent())
        val check = kit.service.check(f)
        assertFalse(check.ok)
        assertTrue(check.findings.none { it.rule == Rules.VERSION }, "the version is set when generating")
        val svg = kit.service.preview("basis")
        assertTrue(svg.startsWith("<svg"))
        assertTrue(svg.contains("VOORBEELD  ·  ${check.findings.size} bevindingen"))
        assertTrue(svg.contains("Zonder gate (bevinding)"))
        assertTrue(svg.contains("Bevindingen (${check.findings.size})"))
        assertFalse(Files.exists(kit.basisDir.resolve("platen/overzichtsplaat-fcd-basis.svg")))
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
