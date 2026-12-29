package com.fcd.studio

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.InUse
import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.edit.Removal
import com.fcd.studio.edit.isName
import com.fcd.studio.model.Kind
import com.fcd.studio.model.YamlError
import com.fcd.studio.store.FcdVersions
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.jackson.jackson
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import org.slf4j.LoggerFactory
import java.nio.file.Path
import java.nio.file.Paths

private val log = LoggerFactory.getLogger("com.fcd.studio")

val json: ObjectMapper = jacksonObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true)

private fun env(name: String): Path? = System.getenv(name)?.takeIf { it.isNotBlank() }?.let { Paths.get(it) }

fun main() {
    val versions =
        FcdVersions(
            studio = System.getenv("APP_VERSION") ?: "0.0.0-dev",
            pipeline = System.getenv("FCD_PIPELINE_VERSION") ?: "0.8.0",
            dashboard = System.getenv("FCD_DASHBOARD_VERSION") ?: "0.5.0",
        )
    seed(env("BASIS_DIR"), env("SEED_BASIS"))
    val service = StudioService(env("BASIS_DIR"), env("WORKSPACE_DIR"), env("SK_DIR"), versions)
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    log.info("FCD-studio {}: basis {}, werkmap {} (port {})", versions.studio, env("BASIS_DIR"), env("WORKSPACE_DIR"), port)
    embeddedServer(Netty, port = port) { module(service) }.start(wait = true)
}

/** Only for a test environment: a FCD-basis to start from when there is none yet (never overwrites). */
fun seed(
    basisDir: Path?,
    from: Path?,
) {
    if (basisDir == null || from == null ||
        !java.nio.file.Files
            .isRegularFile(from)
    ) {
        return
    }
    val file = basisDir.resolve("fcd").resolve("fcd-basis.fcd.yaml")
    if (java.nio.file.Files
            .exists(file)
    ) {
        return
    }
    java.nio.file.Files
        .createDirectories(file.parent)
    java.nio.file.Files
        .copy(from, file)
    log.info("FCD-basis {} gevuld uit {}", file, from)
}

data class CreateFcd(
    val id: String,
    val title: String,
    val owner: String? = null,
)

data class FactoryEdit(
    val title: String? = null,
    val owner: String? = null,
)

data class NewPolicy(
    val name: String,
    val edit: PolicyEdit,
)

data class LabelEdit(
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val statement: String? = null,
)

/** F14: a step in Gegevens. */
data class StepEdit(
    val name: String? = null,
    val title: String? = null,
    val level: String? = null,
    val backlog: Boolean = false,
)

/** F12 and F14: another name for a policy or a step. */
data class RenameRequest(
    val to: String,
)

/** F9: move a gate or a policy one place: up (earlier) or down (later). */
data class MoveRequest(
    val direction: String,
) {
    fun up(): Boolean =
        when (direction) {
            "up" -> true
            "down" -> false
            else -> throw BadRequestException("direction is up of down")
        }
}

/** Removing one or more of one kind; anything that does not match the contract is refused (400). */
data class DeleteRequest(
    val kind: String?,
    val names: List<String?>?,
) {
    fun kind(): Kind = Removal.KINDS[kind] ?: throw BadRequestException("kind is ${Removal.KINDS.keys.joinToString(", ")}")

    fun names(): List<String> {
        val list = names.orEmpty().map { it ?: throw BadRequestException("names bevat een lege naam") }
        if (list.isEmpty() || list.size > Removal.MAX) throw BadRequestException("names heeft 1 tot en met ${Removal.MAX} namen")
        if (list.toSet().size != list.size) throw BadRequestException("names bevat een dubbele naam")
        if (!list.all { isName(it) }) throw BadRequestException("names bevat een naam die geen kebab-case is (a-z, 0-9 en -)")
        return list
    }
}

data class GenerateRequest(
    val version: String,
)

data class ImportRequest(
    val yaml: String,
    val accept: List<String> = emptyList(),
    val remove: List<String> = emptyList(),
)

private const val MAX_BODY = 1_000_000

private suspend inline fun <reified T> ApplicationCall.body(): T {
    val text = receiveText()
    if (text.length > MAX_BODY) throw BadRequestException("body te groot")
    return try {
        json.readValue<T>(text)
    } catch (e: Exception) {
        throw BadRequestException("body past niet bij het contract: ${e.message?.lineSequence()?.firstOrNull()}")
    }
}

private fun ApplicationCall.id(): String = parameters["id"] ?: throw BadRequestException("id ontbreekt")

private fun ApplicationCall.name(): String = parameters["name"] ?: throw BadRequestException("name ontbreekt")

private fun problem(message: String?): Map<String, Any?> = mapOf("message" to (message ?: "fout"))

fun Application.module(service: StudioService) {
    install(ContentNegotiation) { jackson() }
    install(StatusPages) {
        exception<NotFound> { call, e -> call.respond(HttpStatusCode.NotFound, problem(e.message)) }
        exception<InUse> { call, e -> call.respond(HttpStatusCode.UnprocessableEntity, problem(e.message) + ("blocked" to e.blocked)) }
        exception<EditError> { call, e -> call.respond(HttpStatusCode.UnprocessableEntity, problem(e.message)) }
        exception<YamlError> { call, e -> call.respond(HttpStatusCode.UnprocessableEntity, problem(e.message)) }
        exception<CheckFails> { call, e ->
            call.respond(HttpStatusCode.UnprocessableEntity, problem(e.message) + ("check" to e.result.view()))
        }
        exception<BadRequestException> { call, e -> call.respond(HttpStatusCode.BadRequest, problem(e.message)) }
        exception<Throwable> { call, e ->
            log.error("unexpected error", e)
            call.respond(HttpStatusCode.InternalServerError, problem("interne fout"))
        }
    }
    routing {
        get("/health") { call.respond(mapOf("status" to "ok")) }
        route("/v1/fcds") {
            get { call.respond(service.list()) }
            post {
                val b = call.body<CreateFcd>()
                call.respond(HttpStatusCode.Created, service.create(b.id, b.title, b.owner))
            }
            route("/{id}") {
                get { call.respond(service.state(call.id())) }
                get("/yaml") { call.respondText(service.conceptYaml(call.id()), ContentType.Text.Plain) }
                get("/practical") { call.respond(service.practical(call.id())) }
                put("/factory") {
                    val b = call.body<FactoryEdit>()
                    call.respond(
                        service.edit(call.id()) { fcd, _ ->
                            val f = fcd.factory
                            Edits.putFactory(fcd, f?.name ?: "fcd-${call.id()}", b.title, f?.text("version"), b.owner)
                        },
                    )
                }
                // One or more of one kind; what is in use stays (Removal).
                post("/delete") {
                    val b = call.body<DeleteRequest>()
                    call.respond(service.remove(call.id(), b.kind(), b.names()))
                }
                Removal.KINDS.forEach { (path, kind) ->
                    delete("/$path/{name}") { call.respond(service.remove(call.id(), kind, listOf(call.name()))) }
                }
                post("/policies") {
                    val b = call.body<NewPolicy>()
                    call.respond(service.edit(call.id()) { fcd, owned -> Edits.putPolicy(fcd, b.name, b.edit, true, owned) })
                }
                put("/policies/{name}") {
                    val b = call.body<PolicyEdit>()
                    call.respond(service.edit(call.id()) { fcd, owned -> Edits.putPolicy(fcd, call.name(), b, false, owned) })
                }
                post("/perspectives") {
                    val b = call.body<LabelEdit>()
                    val n = b.name ?: throw BadRequestException("name ontbreekt")
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.putPerspective(fcd, n, b.title, b.description, true) })
                }
                put("/perspectives/{name}") {
                    val b = call.body<LabelEdit>()
                    call.respond(
                        service.edit(call.id()) { fcd, _ -> Edits.putPerspective(fcd, call.name(), b.title, b.description, false) },
                    )
                }
                post("/principles") {
                    val b = call.body<LabelEdit>()
                    val n = b.name ?: throw BadRequestException("name ontbreekt")
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.putPrinciple(fcd, n, b.title, b.statement, true) })
                }
                put("/principles/{name}") {
                    val b = call.body<LabelEdit>()
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.putPrinciple(fcd, call.name(), b.title, b.statement, false) })
                }
                post("/gates") {
                    val b = call.body<LabelEdit>()
                    val n = b.name ?: throw BadRequestException("name ontbreekt")
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.putGate(fcd, n, b.title, true) })
                }
                put("/gates/{name}") {
                    val b = call.body<LabelEdit>()
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.putGate(fcd, call.name(), b.title, false) })
                }
                post("/gates/{name}/move") {
                    val b = call.body<MoveRequest>()
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.moveGate(fcd, call.name(), b.up()) })
                }
                post("/gates/{name}/convert") {
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.convertGate(fcd, call.name()) })
                }
                post("/policies/{name}/move") {
                    val b = call.body<MoveRequest>()
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.movePolicy(fcd, call.name(), b.up()) })
                }
                post("/steps") {
                    val b = call.body<StepEdit>()
                    val n = b.name ?: throw BadRequestException("name ontbreekt")
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.putStep(fcd, n, b.title, b.level, b.backlog, true) })
                }
                put("/steps/{name}") {
                    val b = call.body<StepEdit>()
                    call.respond(
                        service.edit(call.id()) { fcd, _ -> Edits.putStep(fcd, call.name(), b.title, b.level, b.backlog, false) },
                    )
                }
                post("/steps/{name}/rename") {
                    val b = call.body<RenameRequest>()
                    call.respond(service.edit(call.id()) { fcd, _ -> Edits.renameStep(fcd, call.name(), b.to) })
                }
                post("/policies/{name}/rename") {
                    val b = call.body<RenameRequest>()
                    call.respond(service.renamePolicy(call.id(), call.name(), b.to))
                }
                get("/changes") { call.respond(service.changes(call.id())) }
                post("/generate") {
                    val b = call.body<GenerateRequest>()
                    call.respond(service.generate(call.id(), b.version))
                }
                get("/preview/overview") {
                    call.respondText(service.preview(call.id()), ContentType.parse("image/svg+xml"))
                }
                get("/plates/{file}") {
                    val file = call.parameters["file"] ?: throw BadRequestException("file ontbreekt")
                    call.respondText(service.plate(call.id(), file), ContentType.parse("image/svg+xml"))
                }
                get("/export") {
                    val id = call.id()
                    val text = service.export(id)
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment
                            .withParameter(
                                ContentDisposition.Parameters.FileName,
                                "fcd-$id-export.fcd.yaml",
                            ).toString(),
                    )
                    call.respondText(text, ContentType.Text.Plain)
                }
                post("/import/preview") {
                    val text = call.receiveText()
                    if (text.length > MAX_BODY) throw BadRequestException("bestand te groot")
                    call.respond(service.importPreview(call.id(), text))
                }
                post("/import") {
                    val b = call.body<ImportRequest>()
                    call.respond(service.importApply(call.id(), b.yaml, b.accept, b.remove))
                }
            }
        }
    }
}
