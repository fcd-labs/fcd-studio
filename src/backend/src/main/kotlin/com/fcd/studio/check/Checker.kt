package com.fcd.studio.check

import com.fasterxml.jackson.databind.JsonNode
import com.fcd.studio.model.Compliance
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.FcdYaml
import com.fcd.studio.model.Kind
import com.fcd.studio.model.Unreadable
import com.networknt.schema.Schema
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion

/** One finding of the check. [policy] is set when the finding is about one policy, so the view can show it there. */
data class Finding(
    val rule: String,
    val where: String,
    val message: String,
    val policy: String? = null,
    /** False: shown, but it does not stop generating (F10: a gate without policies, a gate of a human from before F10). */
    val blocking: Boolean = true,
)

data class CheckResult(
    val findings: List<Finding>,
) {
    /** Right and complete: only then FCD-studio generates (S2). */
    val ok: Boolean get() = findings.none { it.blocking }

    fun view(): Map<String, Any> =
        mapOf(
            "ok" to ok,
            "findings" to
                findings.map {
                    linkedMapOf(
                        "rule" to it.rule,
                        "where" to it.where,
                        "message" to it.message,
                        "policy" to it.policy,
                        "blocking" to it.blocking,
                    ).filterValues { v -> v != null }
                },
        )
}

/** The rules of S2, by name (also in the contract and on the Checkplaat). */
object Rules {
    const val YAML = "yaml"
    const val SCHEMA = "schema"
    const val UNIQUE_NAME = "unique-name"
    const val VERSION = "version"
    const val POLICY_PRINCIPLE = "policy-principle"
    const val POLICY_PERSPECTIVE = "policy-perspective"
    const val POLICY_STEP = "policy-step"
    const val POLICY_GATE = "policy-gate"
    const val STEP_POLICY = "step-policy"
    const val REFERENCE = "reference"
    const val EXPLAIN = "explain"
    const val GATE = "gate"
    const val POLICY_MANUAL = "policy-manual"

    /** What each rule checks, in Dutch: shown in the view and on the Checkplaat. */
    val DESCRIPTIONS: Map<String, String> =
        linkedMapOf(
            YAML to "Het bestand is geldige YAML met bekende soorten",
            SCHEMA to "Elk document past bij het outputcontract (contracts/fcd.schema.json)",
            UNIQUE_NAME to "Elke naam komt per soort één keer voor",
            VERSION to "Het bestand heeft een versie (semantic versioning)",
            POLICY_PRINCIPLE to "Elke policy heeft minstens één principle",
            POLICY_PERSPECTIVE to "Elke policy heeft minstens één perspectief",
            POLICY_STEP to "Elke policy heeft precies één stap",
            POLICY_GATE to "Elke policy heeft precies één gate, of geldt in productie",
            STEP_POLICY to "Elke stap hoort bij precies één policy",
            REFERENCE to "Alles verwijst alleen naar wat bestaat",
            GATE to "Een gate is een groep policies, niet meer en niet minder (blokkeert niet)",
            POLICY_MANUAL to "Een handmatige policy zegt wie checkt (een rol)",
            EXPLAIN to "Elke explain heeft een reden en besloten door, en bij explain ook een einddatum",
        )
}

private val SEMVER = Regex("^(0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)$")

fun isSemver(text: String?): Boolean = text != null && SEMVER.matches(text)

/**
 * S2: are the policies right (juist) and complete (volledig)? What is wrong is shown at once,
 * also while editing, but it never stops editing. Only generating needs a check without findings.
 * [owned]: a FCD-‹naam› (with comply or explain); false for FCD-basis, where every policy applies.
 */
class Checker {
    private val schema: Schema =
        SchemaRegistry
            .withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
            .getSchema(Checker::class.java.getResourceAsStream("/fcd.schema.json") ?: error("fcd.schema.json ontbreekt"))

    fun check(
        fcd: Fcd,
        owned: Boolean,
        unreadable: List<Unreadable> = emptyList(),
    ): CheckResult {
        val f = mutableListOf<Finding>()
        unreadable.forEach { f += Finding(Rules.YAML, "document/${it.index}", it.message) }
        fcd.docs.forEach { doc ->
            val node: JsonNode = FcdYaml.written(doc)
            schema.validate(node).forEach { e ->
                f +=
                    Finding(
                        Rules.SCHEMA,
                        doc.key,
                        "${doc.key} ${e.instanceLocation}: ${e.message}",
                        doc.name.takeIf {
                            doc.kind ==
                                Kind.Policy
                        },
                    )
            }
        }
        unique(fcd, f)
        version(fcd, owned, f)
        policies(fcd, f)
        steps(fcd, f)
        gates(fcd, f)
        references(fcd, f)
        explains(fcd, owned, f)
        return CheckResult(f.distinct())
    }

    private fun unique(
        fcd: Fcd,
        f: MutableList<Finding>,
    ) {
        fcd.docs.groupBy { it.key }.filter { it.value.size > 1 }.forEach { (key, docs) ->
            f += Finding(Rules.UNIQUE_NAME, key, "$key staat ${docs.size} keer in het bestand")
        }
        if (fcd.of(Kind.Factory).size > 1) f += Finding(Rules.UNIQUE_NAME, "Factory", "er is meer dan één Factory")
        if (fcd.of(Kind.Pipeline).size > 1) f += Finding(Rules.UNIQUE_NAME, "Pipeline", "er is meer dan één Pipeline")
    }

    private fun version(
        fcd: Fcd,
        owned: Boolean,
        f: MutableList<Finding>,
    ) {
        val factory = fcd.factory
        when {
            factory == null -> {
                f +=
                    Finding(
                        Rules.VERSION,
                        "Factory",
                        "er is geen Factory met de naam en de versie van deze FCD (FCD-studio zet de versie bij het genereren)",
                    )
            }

            !isSemver(factory.text("version")) -> {
                f += Finding(Rules.VERSION, factory.key, "de versie '${factory.text("version") ?: ""}' is geen semantic versioning (x.y.z)")
            }
        }
        val basis = factory?.text("basisVersion")
        if (owned && factory != null && basis == null) {
            f += Finding(Rules.VERSION, factory.key, "legt niet vast op welke versie van fcd-basis.fcd.yaml deze FCD gebaseerd is")
        }
        if (basis != null && !isSemver(basis)) {
            f += Finding(Rules.VERSION, factory.key, "de versie van FCD-basis '$basis' is geen semantic versioning (x.y.z)")
        }
    }

    private fun policies(
        fcd: Fcd,
        f: MutableList<Finding>,
    ) {
        val steps = fcd.of(Kind.Step)
        val gates = fcd.of(Kind.QualityGate)
        fcd.of(Kind.Policy).forEach { p ->
            val key = p.key
            if (p.list("principles").isEmpty()) f += Finding(Rules.POLICY_PRINCIPLE, key, "${p.label}: geen principle", p.name)
            if (p.list("perspectives").isEmpty()) f += Finding(Rules.POLICY_PERSPECTIVE, key, "${p.label}: geen perspectief", p.name)
            val own = steps.filter { it.text("policy") == p.name }
            when {
                own.isEmpty() -> {
                    f += Finding(Rules.POLICY_STEP, key, "${p.label}: geen stap", p.name)
                }

                own.size > 1 -> {
                    f += Finding(Rules.POLICY_STEP, key, "${p.label}: ${own.size} stappen (${own.joinToString { it.name }})", p.name)
                }
            }
            val inGates = gates.filter { p.name in it.list("policies") }
            val production = p.name in fcd.production()
            when {
                production && inGates.isNotEmpty() -> {
                    f += Finding(Rules.POLICY_GATE, key, "${p.label}: geldt in productie en heeft ook een gate", p.name)
                }

                inGates.isEmpty() && !production -> {
                    f += Finding(Rules.POLICY_GATE, key, "${p.label}: geen gate", p.name)
                }

                inGates.size > 1 -> {
                    f += Finding(Rules.POLICY_GATE, key, "${p.label}: ${inGates.size} gates (${inGates.joinToString { it.name }})", p.name)
                }
            }
        }
    }

    /** F10: a gate is a group of policies; a manual policy says who checks it. */
    private fun gates(
        fcd: Fcd,
        f: MutableList<Finding>,
    ) {
        fcd.of(Kind.QualityGate).forEach { g ->
            if (g.list("policies").isEmpty()) {
                f += Finding(Rules.GATE, g.key, "gate ${g.label}: heeft geen policies", blocking = false)
            }
            if (g.list("beforeSteps").isNotEmpty() || g.text("approver") != null) {
                f +=
                    Finding(
                        Rules.GATE,
                        g.key,
                        "gate ${g.label}: een gate van een mens van vóór F10 (vóór stappen, goedkeurder); " +
                            "zet handmatig op de policies (Gegevens, Omzetten)",
                        blocking = false,
                    )
            }
        }
        fcd.of(Kind.Policy).filter { it.bool("manual") && it.text("approver") == null }.forEach { p ->
            f += Finding(Rules.POLICY_MANUAL, p.key, "${p.label}: handmatig, maar wie checkt (de rol)?", p.name)
        }
    }

    private fun steps(
        fcd: Fcd,
        f: MutableList<Finding>,
    ) {
        fcd.of(Kind.Step).forEach { s ->
            if (s.text("policy") == null) f += Finding(Rules.STEP_POLICY, s.key, "stap ${s.label}: hoort bij geen policy")
        }
    }

    private fun references(
        fcd: Fcd,
        f: MutableList<Finding>,
    ) {
        fun ref(
            from: com.fcd.studio.model.Doc,
            field: String,
            kind: Kind,
            names: List<String>,
            policy: String? = null,
        ) {
            val known = fcd.names(kind)
            names.filterNot { it in known }.forEach {
                f += Finding(Rules.REFERENCE, from.key, "${from.key} $field: '$it' bestaat niet", policy)
            }
        }
        fcd.of(Kind.Policy).forEach { p ->
            ref(p, "principles", Kind.Principle, p.list("principles"), p.name)
            ref(p, "perspectives", Kind.Perspective, p.list("perspectives"), p.name)
            ref(p, "replaces", Kind.Policy, listOfNotNull(p.text("replaces")), p.name)
        }
        fcd.of(Kind.Principle).forEach { ref(it, "partOf", Kind.Principle, it.list("partOf")) }
        fcd.of(Kind.Step).forEach { s ->
            ref(s, "policy", Kind.Policy, listOfNotNull(s.text("policy")), s.text("policy"))
            ref(s, "gate", Kind.QualityGate, listOfNotNull(s.text("gate")))
            ref(s, "after", Kind.Step, listOfNotNull(s.text("after")))
        }
        fcd.of(Kind.QualityGate).forEach { g ->
            ref(g, "policies", Kind.Policy, g.list("policies"))
            ref(g, "beforeSteps", Kind.Step, g.list("beforeSteps"))
        }
        fcd.of(Kind.Pipeline).forEach { p ->
            ref(p, "steps", Kind.Step, p.list("steps"))
            ref(p, "backlog", Kind.Step, p.list("backlog"))
            ref(p, "production", Kind.Policy, p.list("production"))
        }
        fcd.of(Kind.Explanation).forEach { e -> ref(e, "policy", Kind.Policy, listOfNotNull(e.text("policy")), e.text("policy")) }
    }

    private fun explains(
        fcd: Fcd,
        owned: Boolean,
        f: MutableList<Finding>,
    ) {
        val byPolicy = fcd.of(Kind.Explanation).groupBy { it.text("policy") }
        byPolicy.filter { it.key != null && it.value.size > 1 }.forEach { (p, list) ->
            f += Finding(Rules.EXPLAIN, "Policy/$p", "policy $p heeft ${list.size} explains; één per policy", p)
        }
        fcd.of(Kind.Explanation).filter { it.text("policy") == null }.forEach {
            f += Finding(Rules.EXPLAIN, it.key, "explain ${it.name}: bij welke policy?")
        }
        fcd.of(Kind.Policy).forEach { p ->
            val compliance = Compliance.of(p.text("compliance"))
            val e = byPolicy[p.name]?.firstOrNull()
            if (compliance == null) {
                f += Finding(Rules.SCHEMA, p.key, "${p.label}: onbekende keuze '${p.text("compliance")}'", p.name)
                return@forEach
            }
            if (!owned) {
                if (compliance != Compliance.COMPLY || e != null) {
                    f += Finding(Rules.EXPLAIN, p.key, "${p.label}: FCD-basis heeft alle policies, zonder explain", p.name)
                }
                return@forEach
            }
            when (compliance) {
                Compliance.COMPLY -> {
                    if (e != null) f += Finding(Rules.EXPLAIN, p.key, "${p.label}: comply, maar er is een explain", p.name)
                }

                else -> {
                    val soort = if (compliance == Compliance.EXPLAIN) "explain" else "niet van toepassing"
                    if (e == null) {
                        f += Finding(Rules.EXPLAIN, p.key, "${p.label}: $soort zonder explain", p.name)
                    } else {
                        if (e.text("reason") == null) f += Finding(Rules.EXPLAIN, p.key, "${p.label}: de explain heeft geen reden", p.name)
                        if (e.text("decidedBy") == null) {
                            f += Finding(Rules.EXPLAIN, p.key, "${p.label}: de explain heeft geen besloten door", p.name)
                        }
                        if (compliance == Compliance.EXPLAIN && e.text("until") == null) {
                            f += Finding(Rules.EXPLAIN, p.key, "${p.label}: bij explain is de einddatum verplicht", p.name)
                        }
                    }
                }
            }
        }
    }
}
