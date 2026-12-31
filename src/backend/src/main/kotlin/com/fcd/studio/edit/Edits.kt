package com.fcd.studio.edit

import com.fcd.studio.model.Compliance
import com.fcd.studio.model.Doc
import com.fcd.studio.model.Explain
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.Kind
import com.fcd.studio.model.Order
import com.fcd.studio.model.newDoc

/** An edit that cannot be done (422): the check never stops an edit, this is about the request itself. */
open class EditError(
    message: String,
) : Exception(message)

data class NewStep(
    val name: String,
    val title: String?,
    val level: String = "subProduct",
    /** The step it comes after in the pipeline; null: at the end. */
    val after: String? = null,
)

data class NewGate(
    val name: String,
    val title: String?,
)

/** S1 and S6: everything of one policy in one view. */
data class PolicyEdit(
    val title: String?,
    val principles: List<String> = emptyList(),
    val perspectives: List<String> = emptyList(),
    val step: String? = null,
    val newStep: NewStep? = null,
    val gate: String? = null,
    val newGate: NewGate? = null,
    /** Holds in production, after the last gate: then without a gate. */
    val production: Boolean = false,
    val nonNegotiable: Boolean = false,
    val manual: Boolean = false,
    val approver: String? = null,
    val compliance: String? = null,
    val explanation: Explain? = null,
    val replaces: String? = null,
)

private val NAME = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")

fun isName(name: String): Boolean = name.length <= 80 && NAME.matches(name)

fun requireName(
    name: String,
    what: String,
) {
    if (!isName(name)) throw EditError("$what '$name' is geen naam in kebab-case (a-z, 0-9 en -)")
}

/**
 * The edits of FCD-studio. Each one returns a new Fcd; the check (S2) runs afterwards and never stops an edit.
 * [owned]: a FCD-‹naam›; only there comply, explain or not applicable is kept.
 * The delete functions here only remove and clean up; whether something may go is decided in [Removal].
 */
object Edits {
    fun putPolicy(
        fcd: Fcd,
        name: String,
        edit: PolicyEdit,
        create: Boolean,
        owned: Boolean,
    ): Fcd {
        requireName(name, "policy")
        val existing = fcd.find(Kind.Policy, name)
        if (create && existing != null) throw EditError("policy '$name' bestaat al")
        if (!create && existing == null) throw EditError("policy '$name' bestaat niet")
        val compliance =
            Compliance.of(edit.compliance) ?: throw EditError("onbekende keuze '${edit.compliance}' (comply, explain of not-applicable)")
        if (edit.production && (edit.gate != null || edit.newGate != null)) {
            throw EditError("een policy heeft een gate of geldt in productie, niet allebei")
        }
        // The order becomes explicit, so the steps of production come after those of the last gate.
        var out = if (edit.production) Order.materialize(fcd) else fcd

        var policy = (existing ?: newDoc(Kind.Policy, name, null)).copyWith(title = edit.title?.trim()?.takeIf { it.isNotEmpty() })
        policy = policy.with("principles", edit.principles.distinct()).with("perspectives", edit.perspectives.distinct())
        policy = policy.with("nonNegotiable", edit.nonNegotiable)
        policy = policy.with("manual", if (edit.manual) true else null)
        policy = policy.with("approver", edit.approver?.trim()?.takeIf { edit.manual && it.isNotEmpty() })
        policy = policy.with("compliance", if (owned && compliance != Compliance.COMPLY) compliance.wire else null)
        policy = policy.with("replaces", edit.replaces)
        out = out.put(policy)

        edit.newGate?.let { g ->
            requireName(g.name, "gate")
            if (out.find(Kind.QualityGate, g.name) != null) throw EditError("gate '${g.name}' bestaat al")
            out = out.put(newDoc(Kind.QualityGate, g.name, g.title).with("policies", emptyList<String>()))
        }
        edit.newStep?.let { s ->
            requireName(s.name, "stap")
            if (out.find(Kind.Step, s.name) != null) throw EditError("stap '${s.name}' bestaat al")
            if (s.level !in setOf("container", "subProduct")) throw EditError("niveau '${s.level}' is container of subProduct")
            out = out.put(newDoc(Kind.Step, s.name, s.title).with("level", s.level))
            out = insertInPipeline(out, s.name, s.after)
        }

        val gate = edit.newGate?.name ?: edit.gate
        if (gate != null && out.find(Kind.QualityGate, gate) == null) throw EditError("gate '$gate' bestaat niet")
        out =
            out.map { d ->
                if (d.kind != Kind.QualityGate) return@map d
                val policies = d.list("policies")
                when {
                    d.name != gate -> d.with("policies", policies.filterNot { it == name })
                    // Already in this gate: it keeps its place, since the pipeline follows this order (F9).
                    name in policies -> d
                    else -> d.with("policies", policies + name)
                }
            }
        out = inProduction(out) { list -> if (!edit.production) list - name else if (name in list) list else list + name }

        val step = edit.newStep?.name ?: edit.step
        if (step != null && out.find(Kind.Step, step) == null) throw EditError("stap '$step' bestaat niet")
        out =
            out.map { d ->
                when {
                    d.kind != Kind.Step -> d
                    d.name == step -> d.with("policy", name).with("gate", gate)
                    d.text("policy") == name -> d.with("policy", null)
                    else -> d
                }
            }

        out = removeExplanations(out, name)
        if (owned && compliance != Compliance.COMPLY && edit.explanation != null) {
            val e = edit.explanation
            out =
                out.put(
                    newDoc(Kind.Explanation, name, null)
                        .with("policy", name)
                        .with("reason", e.reason?.trim())
                        .with("decidedBy", e.decidedBy?.trim())
                        .with("until", e.until?.trim()),
                )
        }
        return out
    }

    /** Changes the policies that hold in production; an empty list is not written. */
    private fun inProduction(
        fcd: Fcd,
        change: (List<String>) -> List<String>,
    ): Fcd {
        val pipeline = fcd.pipeline ?: return fcd
        val list = change(fcd.production())
        return if (list == fcd.production()) fcd else fcd.put(pipeline.with("production", list.ifEmpty { null }))
    }

    fun deletePolicy(
        fcd: Fcd,
        name: String,
    ): Fcd {
        if (fcd.find(Kind.Policy, name) == null) throw EditError("policy '$name' bestaat niet")
        return removeExplanations(inProduction(fcd.remove(Kind.Policy, name)) { it - name }, name).map { d ->
            when (d.kind) {
                Kind.Step -> if (d.text("policy") == name) d.with("policy", null) else d
                Kind.QualityGate -> d.with("policies", d.list("policies").filterNot { it == name })
                Kind.Policy -> if (d.text("replaces") == name) d.with("replaces", null) else d
                else -> d
            }
        }
    }

    fun putPerspective(
        fcd: Fcd,
        name: String,
        title: String?,
        description: String?,
        create: Boolean,
    ): Fcd {
        requireName(name, "perspectief")
        val existing = fcd.find(Kind.Perspective, name)
        if (create && existing != null) throw EditError("perspectief '$name' bestaat al")
        if (!create && existing == null) throw EditError("perspectief '$name' bestaat niet")
        val doc = (existing ?: newDoc(Kind.Perspective, name, null)).copyWith(title = title?.takeIf { it.isNotBlank() })
        return fcd.put(doc.with("description", description))
    }

    /** Removes the perspective and every reference to it; a policy without a perspective is then a finding (S2). */
    fun deletePerspective(
        fcd: Fcd,
        name: String,
    ): Fcd {
        if (fcd.find(Kind.Perspective, name) == null) throw EditError("perspectief '$name' bestaat niet")
        return fcd.remove(Kind.Perspective, name).map { d ->
            if (d.kind == Kind.Policy) d.with("perspectives", d.list("perspectives").filterNot { it == name }) else d
        }
    }

    fun putPrinciple(
        fcd: Fcd,
        name: String,
        title: String?,
        statement: String?,
        create: Boolean,
    ): Fcd {
        requireName(name, "principle")
        val existing = fcd.find(Kind.Principle, name)
        if (create && existing != null) throw EditError("principle '$name' bestaat al")
        if (!create && existing == null) throw EditError("principle '$name' bestaat niet")
        val doc = (existing ?: newDoc(Kind.Principle, name, null)).copyWith(title = title?.takeIf { it.isNotBlank() })
        return fcd.put(doc.with("statement", statement ?: title))
    }

    fun deletePrinciple(
        fcd: Fcd,
        name: String,
    ): Fcd {
        if (fcd.find(Kind.Principle, name) == null) throw EditError("principle '$name' bestaat niet")
        return fcd.remove(Kind.Principle, name).map { d ->
            when (d.kind) {
                Kind.Policy -> d.with("principles", d.list("principles").filterNot { it == name })
                Kind.Principle -> if (d.list("partOf").contains(name)) d.with("partOf", d.list("partOf").filterNot { it == name }) else d
                else -> d
            }
        }
    }

    fun putGate(
        fcd: Fcd,
        name: String,
        title: String?,
        create: Boolean,
    ): Fcd {
        requireName(name, "gate")
        val existing = fcd.find(Kind.QualityGate, name)
        if (create && existing != null) throw EditError("gate '$name' bestaat al")
        if (!create && existing == null) throw EditError("gate '$name' bestaat niet")
        val doc = existing ?: newDoc(Kind.QualityGate, name, null).with("policies", emptyList<String>())
        return fcd.put(doc.copyWith(title = title?.takeIf { it.isNotBlank() }))
    }

    /** Removes the gate and the steps' references to it; its policies then have no gate, a finding (S2). */
    fun deleteGate(
        fcd: Fcd,
        name: String,
    ): Fcd {
        if (fcd.find(Kind.QualityGate, name) == null) throw EditError("gate '$name' bestaat niet")
        return fcd.remove(Kind.QualityGate, name).map { d ->
            if (d.kind == Kind.Step && d.text("gate") == name) d.with("gate", null) else d
        }
    }

    /**
     * F10: a gate is a group of policies. Converts a gate of a human (before F10): its policies become manual, with the
     * approver of the gate; beforeSteps and approver go from the gate. Steps that only had this gate, keep it.
     */
    fun convertGate(
        fcd: Fcd,
        name: String,
    ): Fcd {
        val gate = fcd.find(Kind.QualityGate, name) ?: throw EditError("gate '$name' bestaat niet")
        val approver = gate.text("approver")
        var out = fcd
        gate.list("policies").forEach { p ->
            val policy = out.find(Kind.Policy, p) ?: return@forEach
            out = out.put(policy.with("manual", true).with("approver", policy.text("approver") ?: approver))
        }
        return out.put(gate.with("beforeSteps", null).with("approver", null))
    }

    /** F14: a step as master data, in Gegevens. [backlog]: not yet in the pipeline. */
    fun putStep(
        fcd: Fcd,
        name: String,
        title: String?,
        level: String?,
        backlog: Boolean,
        create: Boolean,
    ): Fcd {
        requireName(name, "stap")
        val existing = fcd.find(Kind.Step, name)
        if (create && existing != null) throw EditError("stap '$name' bestaat al")
        if (!create && existing == null) throw EditError("stap '$name' bestaat niet")
        val lvl = level ?: existing?.text("level") ?: "subProduct"
        if (lvl !in setOf("container", "subProduct")) throw EditError("niveau '$lvl' is container of subProduct")
        val doc =
            (existing ?: newDoc(Kind.Step, name, null))
                .copyWith(title = title?.trim()?.takeIf { it.isNotEmpty() })
                .with("level", lvl)
                .with("status", if (backlog) "backlog" else null)
                .let { if (backlog) it else it.with("after", null) }
        var out = fcd.put(doc)
        val pipeline = out.pipeline ?: newDoc(Kind.Pipeline, "pipeline", "Pipeline").with("steps", emptyList<String>())
        val steps = pipeline.list("steps").filterNot { it == name }
        val back = pipeline.list("backlog").filterNot { it == name }
        val wasIn = name in pipeline.list("steps")
        out =
            out.put(
                if (backlog) {
                    pipeline.with("steps", steps).with("backlog", back + name)
                } else {
                    pipeline.with("steps", if (wasIn) pipeline.list("steps") else steps + name).with("backlog", back)
                },
            )
        return out
    }

    /** F14: removes the step from the pipeline; its policy then has no step, a finding (S2). */
    fun deleteStep(
        fcd: Fcd,
        name: String,
    ): Fcd {
        if (fcd.find(Kind.Step, name) == null) throw EditError("stap '$name' bestaat niet")
        return fcd.remove(Kind.Step, name).map { d ->
            when (d.kind) {
                Kind.Pipeline -> d.with("steps", d.list("steps") - name).with("backlog", d.list("backlog") - name)
                Kind.Step -> if (d.text("after") == name) d.with("after", null) else d
                Kind.QualityGate -> d.with("beforeSteps", d.list("beforeSteps") - name).with("afterSteps", null)
                else -> d
            }
        }
    }

    /** F14: a step gets another name; the pipeline and the other steps follow. */
    fun renameStep(
        fcd: Fcd,
        from: String,
        to: String,
    ): Fcd {
        requireName(to, "stap")
        if (fcd.find(Kind.Step, from) == null) throw EditError("stap '$from' bestaat niet")
        if (from == to) return fcd
        if (fcd.find(Kind.Step, to) != null) throw EditError("stap '$to' bestaat al")

        fun swap(list: List<String>) = list.map { if (it == from) to else it }
        return fcd.map { d ->
            when {
                d.kind == Kind.Step && d.name == from -> renamed(d, to)
                d.kind == Kind.Step && d.text("after") == from -> d.with("after", to)
                d.kind == Kind.Pipeline -> d.with("steps", swap(d.list("steps"))).with("backlog", swap(d.list("backlog")))
                d.kind == Kind.QualityGate -> d.with("beforeSteps", swap(d.list("beforeSteps"))).with("afterSteps", null)
                else -> d
            }
        }
    }

    /** F12: a policy gets another name; its step, gate, explain and "in de plaats van" follow. */
    fun renamePolicy(
        fcd: Fcd,
        from: String,
        to: String,
    ): Fcd {
        requireName(to, "policy")
        if (fcd.find(Kind.Policy, from) == null) throw EditError("policy '$from' bestaat niet")
        if (from == to) return fcd
        if (fcd.find(Kind.Policy, to) != null) throw EditError("policy '$to' bestaat al")
        return inProduction(fcd) { list -> list.map { if (it == from) to else it } }.map { d ->
            when {
                d.kind == Kind.Policy && d.name == from -> {
                    renamed(d, to)
                }

                d.kind == Kind.Policy && d.text("replaces") == from -> {
                    d.with("replaces", to)
                }

                d.kind == Kind.Step && d.text("policy") == from -> {
                    d.with("policy", to)
                }

                d.kind == Kind.QualityGate -> {
                    d.with("policies", d.list("policies").map { if (it == from) to else it })
                }

                d.kind == Kind.Explanation && d.text("policy") == from -> {
                    (if (d.name == from) renamed(d, to) else d).with("policy", to)
                }

                else -> {
                    d
                }
            }
        }
    }

    private fun renamed(
        d: Doc,
        name: String,
    ): Doc = Doc(d.kind, name, d.title, d.spec.deepCopy(), null)

    /** F9: a gate one place earlier ([up]) or later in the order; the pipeline follows. */
    fun moveGate(
        fcd: Fcd,
        name: String,
        up: Boolean,
    ): Fcd {
        if (fcd.find(Kind.QualityGate, name) == null) throw EditError("gate '$name' bestaat niet")
        val out = Order.materialize(fcd)
        val order = Order.gates(out).map { it.name }.toMutableList()
        val i = order.indexOf(name)
        val j = if (up) i - 1 else i + 1
        if (j !in order.indices) return out
        order[i] = order[j].also { order[j] = order[i] }
        return out.put(out.pipeline!!.with("gates", order))
    }

    /** F9: a policy one place earlier ([up]) or later within its gate, or within production; the pipeline follows. */
    fun movePolicy(
        fcd: Fcd,
        name: String,
        up: Boolean,
    ): Fcd {
        if (fcd.find(Kind.Policy, name) == null) throw EditError("policy '$name' bestaat niet")
        val out = Order.materialize(fcd)
        if (name in out.production()) return inProduction(out) { moved(it, name, up) }
        val gate =
            out.of(Kind.QualityGate).singleOrNull { name in it.list("policies") }
                ?: throw EditError("policy '$name' heeft geen gate: zet hem eerst in een gate")
        return out.put(gate.with("policies", moved(gate.list("policies"), name, up)))
    }

    private fun moved(
        list: List<String>,
        name: String,
        up: Boolean,
    ): List<String> {
        val order = list.toMutableList()
        val i = order.indexOf(name)
        val j = if (up) i - 1 else i + 1
        if (j in order.indices) order[i] = order[j].also { order[j] = order[i] }
        return order
    }

    /** The Factory: what the FCD is, with its version (and the version of FCD-basis it is based on). */
    fun putFactory(
        fcd: Fcd,
        name: String,
        title: String?,
        version: String?,
        owner: String?,
        basisVersion: String? = fcd.basisVersion,
    ): Fcd {
        val existing = fcd.factory
        val base = existing ?: newDoc(Kind.Factory, name, null)
        val doc =
            base
                .copyWith(title = title?.takeIf { it.isNotBlank() } ?: base.title)
                .with("version", version)
                .with("owner", owner ?: base.text("owner"))
                .with("basisVersion", basisVersion)
        return if (existing == null) Fcd(listOf(doc) + fcd.docs) else fcd.put(doc)
    }

    fun insertInPipeline(
        fcd: Fcd,
        step: String,
        after: String?,
    ): Fcd {
        val pipeline: Doc = fcd.pipeline ?: newDoc(Kind.Pipeline, "pipeline", "Pipeline").with("steps", emptyList<String>())
        val steps = pipeline.list("steps").filterNot { it == step }.toMutableList()
        val i = if (after == null) -1 else steps.indexOf(after)
        if (i < 0) steps += step else steps.add(i + 1, step)
        return fcd.put(pipeline.with("steps", steps))
    }

    private fun removeExplanations(
        fcd: Fcd,
        policy: String,
    ): Fcd = Fcd(fcd.docs.filterNot { it.kind == Kind.Explanation && it.text("policy") == policy })
}
