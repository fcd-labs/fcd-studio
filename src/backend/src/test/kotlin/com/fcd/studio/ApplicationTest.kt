package com.fcd.studio

import com.fasterxml.jackson.databind.JsonNode
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The API of the contract (contracts/studio-api.openapi.yaml), on a FCD-studio with the test basis. */
class ApplicationTest {
    @Test
    fun `the routes of the contract`() {
        val kit = TestKit()
        testApplication {
            application { module(kit.service) }
            assertEquals("ok", json.readTree(client.get("/health").bodyAsText())["status"].asText())

            val list = json.readTree(client.get("/v1/fcds").bodyAsText())
            assertEquals("basis", list[0]["id"].asText())

            val state = json.readTree(client.get("/v1/fcds/basis").bodyAsText())
            assertTrue(state["check"]["ok"].asBoolean())
            val policy = state["policies"].first { it["name"].asText() == "no-secrets" }

            // S1: one view per policy; the check (S2) comes back with the state.
            val edit =
                mapOf(
                    "title" to policy["title"].asText(),
                    "principles" to emptyList<String>(),
                    "perspectives" to listOf("security"),
                    "step" to "secrets",
                    "gate" to "deploy",
                    "nonNegotiable" to true,
                )
            val r =
                client.put("/v1/fcds/basis/policies/no-secrets") {
                    contentType(ContentType.Application.Json)
                    setBody(json.writeValueAsString(edit))
                }
            assertEquals(HttpStatusCode.OK, r.status)
            val after: JsonNode = json.readTree(r.bodyAsText())
            assertTrue(after["check"]["findings"].any { it["rule"].asText() == "policy-principle" })

            // S3: generating is refused while it is not right and complete.
            val g =
                client.post("/v1/fcds/basis/generate") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"version":"1.1.0"}""")
                }
            assertEquals(HttpStatusCode.UnprocessableEntity, g.status)

            // A body that does not match the contract.
            val bad =
                client.put("/v1/fcds/basis/policies/no-secrets") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"titel":"x"}""")
                }
            assertEquals(HttpStatusCode.BadRequest, bad.status)
            assertEquals(HttpStatusCode.NotFound, client.get("/v1/fcds/bestaat-niet").status)

            // S5 via the API.
            val c =
                client.post("/v1/fcds") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"id":"startup","title":"FCD-startup","owner":"eigenaar startup"}""")
                }
            assertEquals(HttpStatusCode.Created, c.status)
            assertTrue(client.get("/v1/fcds/startup/export").bodyAsText().contains("kind: Factory"))
        }
    }
}
