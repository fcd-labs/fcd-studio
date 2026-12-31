package com.fcd.studio.model

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.JsonNodeFactory
import com.fasterxml.jackson.databind.node.ObjectNode

/** The kinds of the way of working (fcd-‹naam›.fcd.yaml), in the order they are written. */
enum class Kind {
    Factory,
    Perspective,
    Principle,
    Policy,
    QualityGate,
    Pipeline,
    Step,
    Explanation,
    ;

    companion object {
        fun of(text: String?): Kind? = entries.firstOrNull { it.name == text }
    }
}

/** The fields of each kind in the order they are written, so a diff stays small. Unknown fields go last. */
val FIELD_ORDER: Map<Kind, List<String>> =
    mapOf(
        Kind.Factory to listOf("description", "owner", "version", "basisVersion"),
        Kind.Perspective to listOf("description", "placeholder"),
        Kind.Principle to listOf("statement", "partOf"),
        Kind.Policy to
            listOf(
                "principles",
                "perspectives",
                "nonNegotiable",
                "manual",
                "approver",
                "compliance",
                "replaces",
                "decisions",
                "environment",
                "subProduct",
                "wayOfWorking",
                "thresholds",
                "open",
            ),
        Kind.QualityGate to listOf("policies", "beforeSteps", "decidedBy", "approver", "afterSteps"),
        Kind.Pipeline to listOf("gates", "production", "steps", "backlog"),
        Kind.Step to listOf("level", "policy", "gate", "status", "after"),
        Kind.Explanation to listOf("policy", "reason", "decidedBy", "until"),
    )

/** Fields that stay in the file even when empty (required by the schema; the check reports them). */
val REQUIRED_LISTS: Map<Kind, Set<String>> =
    mapOf(Kind.QualityGate to setOf("policies"), Kind.Pipeline to setOf("steps"), Kind.Policy to setOf("principles", "perspectives"))

const val API_VERSION = "fcd/v0"

/** One YAML document. [raw] is the document as read, for the schema check. */
data class Doc(
    val kind: Kind,
    val name: String,
    val title: String?,
    val spec: ObjectNode,
    val raw: JsonNode? = null,
) {
    val key: String get() = "${kind.name}/$name"

    val label: String get() = title ?: name

    fun text(field: String): String? =
        spec
            .get(field)
            ?.takeIf { it.isValueNode && !it.isNull }
            ?.asText()
            ?.takeIf { it.isNotEmpty() }

    fun list(field: String): List<String> =
        spec.get(field)?.takeIf { it.isArray }?.mapNotNull { n -> n.takeIf { it.isValueNode }?.asText() } ?: emptyList()

    fun bool(field: String): Boolean = spec.get(field)?.asBoolean(false) ?: false

    fun copyWith(
        title: String? = this.title,
        spec: ObjectNode = this.spec.deepCopy(),
    ): Doc = Doc(kind, name, title, spec, null)

    /** A copy with one field changed; null, an empty text or an empty list removes the field. */
    fun with(
        field: String,
        value: Any?,
    ): Doc {
        val s = spec.deepCopy()
        when (value) {
            null -> s.remove(field)
            is String -> if (value.isBlank()) s.remove(field) else s.put(field, value)
            is Boolean -> if (value) s.put(field, true) else s.remove(field)
            is List<*> -> s.set<ArrayNode>(field, strings(value.filterIsInstance<String>()))
            is JsonNode -> s.set<JsonNode>(field, value)
            else -> error("unsupported value for $field")
        }
        return copyWith(spec = s)
    }

    /** The document as it is written: apiVersion, kind, metadata, spec, in a fixed order. */
    fun toNode(): ObjectNode {
        val f = JsonNodeFactory.instance
        val node = f.objectNode()
        node.put("apiVersion", API_VERSION)
        node.put("kind", kind.name)
        val metadata = node.putObject("metadata")
        metadata.put("name", name)
        if (!title.isNullOrBlank()) metadata.put("title", title)
        val ordered = f.objectNode()
        val order = FIELD_ORDER.getValue(kind)
        val keep = REQUIRED_LISTS[kind].orEmpty()
        (order + spec.fieldNames().asSequence().filterNot { it in order }).forEach { field ->
            val value = spec.get(field) ?: return@forEach
            if (isEmpty(value) && field !in keep) return@forEach
            ordered.set<JsonNode>(field, value)
        }
        if (!ordered.isEmpty) node.set<JsonNode>("spec", ordered)
        return node
    }

    private fun isEmpty(value: JsonNode): Boolean =
        value.isNull || (value.isTextual && value.asText().isEmpty()) || (value.isContainerNode && value.isEmpty)
}

fun newSpec(): ObjectNode = JsonNodeFactory.instance.objectNode()

fun strings(values: List<String>): ArrayNode = JsonNodeFactory.instance.arrayNode().also { a -> values.forEach { a.add(it) } }

fun newDoc(
    kind: Kind,
    name: String,
    title: String?,
): Doc = Doc(kind, name, title?.takeIf { it.isNotBlank() }, newSpec())

/** All documents of one way of working (fcd-basis.fcd.yaml or fcd-‹naam›.fcd.yaml). */
data class Fcd(
    val docs: List<Doc>,
) {
    fun of(kind: Kind): List<Doc> = docs.filter { it.kind == kind }

    fun find(
        kind: Kind,
        name: String?,
    ): Doc? = docs.firstOrNull { it.kind == kind && it.name == name }

    fun names(kind: Kind): Set<String> = of(kind).map { it.name }.toSet()

    val factory: Doc? get() = of(Kind.Factory).firstOrNull()
    val pipeline: Doc? get() = of(Kind.Pipeline).firstOrNull()

    /** The policies that hold in production, in their order: after the last gate, so without a gate. */
    fun production(): List<String> = pipeline?.list("production").orEmpty()

    val version: String? get() = factory?.text("version")
    val basisVersion: String? get() = factory?.text("basisVersion")

    /** The steps in the order of the pipeline, then the backlog, then steps the pipeline does not name. */
    fun stepsInOrder(): List<Doc> {
        val order = pipeline?.list("steps").orEmpty() + pipeline?.list("backlog").orEmpty()
        val steps = of(Kind.Step)
        val byName = steps.associateBy { it.name }
        val ordered = order.mapNotNull { byName[it] }.distinct()
        return ordered + steps.filterNot { it in ordered }
    }

    /** Replaces the document with the same key, or adds it. */
    fun put(doc: Doc): Fcd {
        val i = docs.indexOfFirst { it.key == doc.key }
        return if (i < 0) Fcd(docs + doc) else Fcd(docs.toMutableList().also { it[i] = doc })
    }

    fun remove(
        kind: Kind,
        name: String,
    ): Fcd = Fcd(docs.filterNot { it.kind == kind && it.name == name })

    fun map(transform: (Doc) -> Doc): Fcd = Fcd(docs.map(transform))

    /** Sorted by kind (the fixed order); within a kind the order stays as it is. */
    fun sorted(): Fcd = Fcd(docs.sortedBy { it.kind.ordinal })
}
