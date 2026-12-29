package com.fcd.studio

import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.InUse
import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.model.Explain
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.Kind
import com.fcd.studio.model.PolicyView
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Removing many at once; what is in use stays (doc/changes, meerdere-verwijderen). The numbers are those of its tests. */
class RemovalTest {
    private fun concept(
        s: StudioService,
        id: String = "basis",
    ): Fcd = s.folder(id).conceptFcd().fcd

    private fun kitWithStartup(): TestKit = TestKit().also { it.service.create("startup", "FCD-startup", "eigenaar startup") }

    private fun ownPolicy(replaces: String?) =
        PolicyEdit(
            title = "De data staat in bestanden",
            principles = listOf("datamodel-first"),
            perspectives = listOf("architecture"),
            gate = "code",
            replaces = replaces,
        )

    @Suppress("UNCHECKED_CAST")
    private fun blocked(
        state: Map<String, Any?>,
        list: String,
        name: String,
    ): String? = (state[list] as List<Map<String, Any?>>).first { it["name"] == name }["usedBy"] as String?

    @Test
    fun `1 many policies at once, their steps stay without a policy and they leave their gate`() {
        val s = TestKit().service
        val state = s.remove("basis", Kind.Policy, listOf("unit-testing", "database-postgresql"))
        val fcd = concept(s)
        assertEquals(setOf("end-to-end-playwright", "no-secrets"), fcd.names(Kind.Policy).toSet())
        assertNull(fcd.find(Kind.Step, "unit-tests")!!.text("policy"))
        assertEquals(emptyList(), fcd.find(Kind.QualityGate, "code")!!.list("policies"))
        // What became free can go now; what is still used cannot.
        assertNull(blocked(state, "steps", "unit-tests"))
        assertNull(blocked(state, "gates", "code"))
        assertNull(blocked(state, "principles", "datamodel-first"))
        assertNotNull(blocked(state, "principles", "automated-testing"))
        s.remove("basis", Kind.Step, listOf("unit-tests", "schema-check"))
        s.remove("basis", Kind.QualityGate, listOf("code"))
        s.remove("basis", Kind.Principle, listOf("datamodel-first"))
        s.remove("basis", Kind.Perspective, listOf("architecture"))
        val after = concept(s)
        assertEquals(listOf("secrets", "end-to-end-tests"), after.pipeline!!.list("steps"))
        assertTrue(s.check(s.folder("basis")).ok, s.check(s.folder("basis")).findings.toString())
    }

    @Test
    fun `2 what is in use cannot go, and the concept does not change`() {
        val s = TestKit().service
        val before = concept(s)
        val state = s.state("basis")
        listOf(
            Triple(Kind.Perspective, "perspectives", "testing"),
            Triple(Kind.Principle, "principles", "automated-testing"),
            Triple(Kind.QualityGate, "gates", "deploy"),
            Triple(Kind.Step, "steps", "secrets"),
        ).forEach { (kind, list, name) ->
            val e = assertFailsWith<InUse> { s.remove("basis", kind, listOf(name)) }
            assertTrue(e.blocked.getValue(name).startsWith("in gebruik door "), e.message)
            // The state says the same beforehand.
            assertEquals(e.blocked[name], blocked(state, list, name))
        }
        assertEquals(
            "in gebruik door 2 policies: \"Elke wijziging heeft unittests\", \"End-to-end testen met Playwright\"",
            blocked(state, "perspectives", "testing"),
        )
        assertEquals(before.docs.map { it.name to it.spec }, concept(s).docs.map { it.name to it.spec })
        assertEquals(false, s.folder("basis").hasConcept())
    }

    @Test
    fun `3 a principle with one under it, and a policy with another in its place`() {
        val s = TestKit().service
        s.edit("basis") { fcd, _ ->
            val parent = Edits.putPrinciple(fcd, "parent", "Boven", null, create = true)
            val child = Edits.putPrinciple(parent, "child", "Onder", null, create = true)
            child.put(child.find(Kind.Principle, "child")!!.with("partOf", listOf("parent")))
        }
        val e = assertFailsWith<InUse> { s.remove("basis", Kind.Principle, listOf("parent")) }
        assertEquals("heeft een principle eronder: \"Onder\"", e.blocked["parent"])
        // Also not together: first the one under it.
        assertFailsWith<InUse> { s.remove("basis", Kind.Principle, listOf("child", "parent")) }
        s.remove("basis", Kind.Principle, listOf("child"))
        s.remove("basis", Kind.Principle, listOf("parent"))
        assertNull(concept(s).find(Kind.Principle, "parent"))

        s.edit("basis") { fcd, owned -> Edits.putPolicy(fcd, "data-in-files", ownPolicy("database-postgresql"), true, owned) }
        val replaced = assertFailsWith<InUse> { s.remove("basis", Kind.Policy, listOf("database-postgresql")) }
        assertTrue(replaced.message!!.contains("De data staat in bestanden"))
    }

    @Test
    fun `4 all or nothing, one in use or unknown and nothing is removed`() {
        val s = TestKit().service
        s.edit("basis") { fcd, _ -> Edits.putPerspective(fcd, "free", "Vrij", null, create = true) }
        val e = assertFailsWith<InUse> { s.remove("basis", Kind.Perspective, listOf("free", "testing")) }
        assertEquals(setOf("testing"), e.blocked.keys)
        assertNotNull(concept(s).find(Kind.Perspective, "free"))
        assertFailsWith<EditError> { s.remove("basis", Kind.Perspective, listOf("free", "nope")) }
        assertNotNull(concept(s).find(Kind.Perspective, "free"))
        s.remove("basis", Kind.Perspective, listOf("free"))
        assertNull(concept(s).find(Kind.Perspective, "free"))
    }

    @Test
    fun `5 and 6 the route refuses wrong input, and removing one follows the same rule`() {
        val kit = TestKit()
        testApplication {
            application { module(kit.service) }

            suspend fun HttpClient.remove(body: String): HttpResponse =
                post("/v1/fcds/basis/delete") {
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            val many = (1..101).joinToString(",") { "\"n$it\"" }
            listOf(
                """{"kind":"policies","names":[]}""",
                """{"kind":"policies","names":[$many]}""",
                """{"kind":"policies","names":["no-secrets","no-secrets"]}""",
                """{"kind":"policies","names":[null]}""",
                """{"kind":"policies","names":["../no-secrets"]}""",
                """{"kind":"policies","names":["no-secrets\n"]}""",
                """{"kind":"policies"}""",
                """{"kind":"pipeline","names":["pipeline"]}""",
                """{"kind":"Policy","names":["no-secrets"]}""",
                """{"names":["no-secrets"]}""",
                """{"kind":"policies","names":["no-secrets"],"force":true}""",
                """geen json""",
            ).forEach { assertEquals(HttpStatusCode.BadRequest, client.remove(it).status, it) }
            assertEquals(HttpStatusCode.UnprocessableEntity, client.remove("""{"kind":"policies","names":["nope"]}""").status)
            assertEquals(false, kit.service.folder("basis").hasConcept())

            val inUse = client.remove("""{"kind":"gates","names":["code"]}""")
            assertEquals(HttpStatusCode.UnprocessableEntity, inUse.status)
            val why = json.readTree(inUse.bodyAsText())["blocked"]["code"].asText()
            assertTrue(why.startsWith("in gebruik door 2 policies"), why)

            listOf("gates/code", "steps/secrets", "principles/datamodel-first", "perspectives/security").forEach {
                val one = client.delete("/v1/fcds/basis/$it")
                assertEquals(HttpStatusCode.UnprocessableEntity, one.status, it)
                assertTrue(json.readTree(one.bodyAsText())["blocked"].size() == 1)
            }
            assertEquals(false, kit.service.folder("basis").hasConcept())

            assertEquals(HttpStatusCode.OK, client.delete("/v1/fcds/basis/policies/no-secrets").status)
            val ok = client.remove("""{"kind":"steps","names":["secrets"]}""")
            assertEquals(HttpStatusCode.OK, ok.status)
            assertTrue(json.readTree(ok.bodyAsText())["steps"].none { it["name"].asText() == "secrets" })
        }
    }

    @Test
    fun `7 in a FCD-naam a policy of FCD-basis stays, an own policy can go with its explain`() {
        val kit = kitWithStartup()
        val s = kit.service
        val state = s.edit("startup") { fcd, owned ->
            val edit = ownPolicy(null).copy(compliance = "explain", explanation = Explain("Prototype", "eigenaar", "2027-03-31"))
            Edits.putPolicy(fcd, "data-in-files", edit, true, owned)
        }
        assertEquals("komt uit FCD-basis: kies niet van toepassing", blocked(state, "policies", "no-secrets"))
        assertNull(blocked(state, "policies", "data-in-files"))
        assertFailsWith<InUse> { s.remove("startup", Kind.Policy, listOf("data-in-files", "no-secrets")) }
        assertEquals(1, concept(s, "startup").of(Kind.Explanation).size)
        s.edit("startup") { fcd, owned ->
            val edit = ownPolicy(null).copy(compliance = "explain", explanation = Explain("Later", "eigenaar", "2027-03-31"))
            Edits.putPolicy(fcd, "data-elsewhere", edit, true, owned)
        }
        assertEquals(2, concept(s, "startup").of(Kind.Explanation).size)
        s.remove("startup", Kind.Policy, listOf("data-in-files", "data-elsewhere"))
        assertNull(concept(s, "startup").find(Kind.Policy, "data-in-files"))
        assertEquals(0, concept(s, "startup").of(Kind.Explanation).size)

        // A policy that is not applicable still counts as use.
        s.edit("startup") { fcd, owned ->
            val v = PolicyView.of(fcd, fcd.find(Kind.Policy, "database-postgresql")!!)
            val edit = TestKit.editOf(v).copy(compliance = "not-applicable", explanation = Explain("Geen data", "eigenaar", null))
            Edits.putPolicy(fcd, "database-postgresql", edit, false, owned)
        }
        assertFailsWith<InUse> { s.remove("startup", Kind.Principle, listOf("datamodel-first")) }

        // Without the copy of FCD-basis it is unknown which policies are own: none can go.
        s.edit("startup") { fcd, owned -> Edits.putPolicy(fcd, "data-in-files", ownPolicy(null), true, owned) }
        Files.delete(s.folder("startup").basisCopy)
        assertFailsWith<InUse> { s.remove("startup", Kind.Policy, listOf("data-in-files")) }
    }

    @Test
    fun `8 the import of a new FCD-basis removes only what is gone from FCD-basis`() {
        val kit = kitWithStartup()
        val s = kit.service
        val next = TestKit.nextBasisText()
        assertFailsWith<EditError> { s.importApply("startup", next, accept = emptyList(), remove = listOf("no-secrets")) }
        assertNotNull(concept(s, "startup").find(Kind.Policy, "no-secrets"))
        s.importApply("startup", next, accept = emptyList(), remove = listOf("database-postgresql"))
        assertNull(concept(s, "startup").find(Kind.Policy, "database-postgresql"))
    }
}
