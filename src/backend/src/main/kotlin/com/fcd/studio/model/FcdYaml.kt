package com.fcd.studio.model

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper

/** A document that cannot be read: no known kind or no name. The check reports it. */
data class Unreadable(
    val index: Int,
    val message: String,
)

data class Parsed(
    val fcd: Fcd,
    val unreadable: List<Unreadable>,
)

class YamlError(
    message: String,
) : Exception(message)

/** Reads and writes a way of working: several YAML documents in one file. */
object FcdYaml {
    fun header(file: String): String =
        "# $file: de way of working, met de policies en hun eigenschappen.\n" +
            "# Geschreven door FCD-studio; wijzig via FCD-studio. Schema: contracts/fcd.schema.json (fcd/v0).\n" +
            "# afterSteps bij een quality gate is afgeleid (uit de stappen en hun volgorde).\n"

    val mapper: YAMLMapper =
        YAMLMapper(
            YAMLFactory
                .builder()
                .enable(YAMLGenerator.Feature.MINIMIZE_QUOTES)
                .enable(YAMLGenerator.Feature.INDENT_ARRAYS_WITH_INDICATOR)
                .disable(YAMLGenerator.Feature.SPLIT_LINES)
                .build(),
        )

    fun nodes(text: String): List<JsonNode> =
        try {
            mapper
                .readerFor(JsonNode::class.java)
                .readValues<JsonNode>(text)
                .readAll()
                .filterNot { it == null || it.isNull || it.isMissingNode }
        } catch (e: Exception) {
            throw YamlError("Het bestand is geen geldige YAML: ${e.message?.lineSequence()?.firstOrNull()}")
        }

    fun parse(text: String): Parsed {
        val docs = mutableListOf<Doc>()
        val unreadable = mutableListOf<Unreadable>()
        nodes(text).forEachIndexed { i, node ->
            val kind = Kind.of(node.path("kind").asText(null))
            val name = node.path("metadata").path("name").asText("")
            when {
                !node.isObject -> {
                    unreadable += Unreadable(i + 1, "document ${i + 1} is geen object")
                }

                kind == null -> {
                    unreadable += Unreadable(i + 1, "document ${i + 1}: onbekend kind '${node.path("kind").asText("")}'")
                }

                name.isBlank() -> {
                    unreadable += Unreadable(i + 1, "document ${i + 1} (${kind.name}): metadata.name ontbreekt")
                }

                else -> {
                    val spec = node.get("spec") as? ObjectNode ?: newSpec()
                    val title = node.path("metadata").get("title")?.asText()
                    docs += Doc(kind, name, title, spec.deepCopy(), node)
                }
            }
        }
        return Parsed(Fcd(docs), unreadable)
    }

    fun write(
        fcd: Fcd,
        file: String,
    ): String {
        val out = StringBuilder(header(file))
        Derive
            .apply(fcd)
            .sorted()
            .docs
            .forEach { out.append(mapper.writeValueAsString(it.toNode())) }
        return out.toString()
    }

    /** Plain documents (other kinds, such as Environment and Dashboard), written as they are. */
    fun writeNodes(
        nodes: List<JsonNode>,
        header: String,
    ): String {
        val out = StringBuilder(header)
        nodes.forEach { out.append(mapper.writeValueAsString(it)) }
        return out.toString()
    }

    /** The node of a document as it is written, for the schema check. */
    fun written(doc: Doc): JsonNode = mapper.readTree(mapper.writeValueAsString(doc.toNode()))
}

/**
 * Derived fields, computed by FCD-studio and never edited:
 * QualityGate.afterSteps = the steps with this gate, in the order of the Pipeline, without backlog
 * and without the steps the gate comes before (a gate of a human, beforeSteps).
 */
object Derive {
    fun apply(input: Fcd): Fcd {
        // With an explicit order of gates and policies, the steps of the pipeline follow from it (F9).
        val fcd = Order.deriveSteps(input)
        val order = fcd.pipeline?.list("steps").orEmpty()
        val steps = fcd.of(Kind.Step).associateBy { it.name }
        return fcd.map { doc ->
            if (doc.kind != Kind.QualityGate) return@map doc
            val before = doc.list("beforeSteps").toSet()
            val after =
                order.filter { s ->
                    val step = steps[s]
                    step != null && step.text("gate") == doc.name && step.text("status") != "backlog" && s !in before
                }
            val spec = doc.spec.deepCopy()
            spec.remove("afterSteps")
            if (after.isNotEmpty()) {
                val list: ArrayNode = JsonNodeFactory.instance.arrayNode()
                after.forEach { list.add(it) }
                spec.set<ArrayNode>("afterSteps", list)
            }
            doc.copyWith(spec = spec)
        }
    }
}
