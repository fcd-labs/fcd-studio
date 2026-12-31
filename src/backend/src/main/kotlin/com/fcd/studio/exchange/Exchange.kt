package com.fcd.studio.exchange

import com.fcd.studio.diff.FcdDiff
import com.fcd.studio.diff.PolicyChange
import com.fcd.studio.diff.PolicyDiff
import com.fcd.studio.edit.EditError
import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.model.Compliance
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.Kind
import com.fcd.studio.model.PolicyView

/**
 * Import and export go via a file, not via a pull request.
 * S4: an owner exports only the difference with FCD-basis (own and changed policies, no explains); sim007 imports it.
 * S11: the owner imports a new fcd-basis.fcd.yaml into his FCD-‹naam›.
 * Both: per policy the difference, and a choice per policy what is taken over.
 */
object Exchange {
    /** S4: own policies and changed policies of a FCD-‹naam›, compared with the FCD-basis it is based on. */
    fun export(
        fcd: Fcd,
        basis: Fcd,
    ): Fcd {
        val diff = PolicyDiff.compare(basis, fcd, PolicyDiff.OWNER_PROPERTIES)
        val names =
            diff.policies
                .filter { it.change != FcdDiff.REMOVED }
                .map { it.policy }
                .toSet()
        val docs = mutableListOf<com.fcd.studio.model.Doc>()
        fcd.factory?.let { docs += it }
        names.forEach { n ->
            val policy = fcd.find(Kind.Policy, n) ?: return@forEach
            docs += policy.with("compliance", null).with("replaces", null)
            val view = PolicyView.of(fcd, policy)
            view.principles.mapNotNull { fcd.find(Kind.Principle, it) }.forEach { docs += it }
            view.perspectives.mapNotNull { fcd.find(Kind.Perspective, it) }.forEach { docs += it }
            view.steps.mapNotNull { fcd.find(Kind.Step, it) }.forEach { docs += it }
            view.gates.mapNotNull { fcd.find(Kind.QualityGate, it) }.forEach { g ->
                docs += g.with("policies", g.list("policies").filter { it in names })
            }
        }
        fcd.pipeline?.let { p -> docs += p.with("production", fcd.production().filter { it in names }.ifEmpty { null }) }
        return Fcd(docs.distinctBy { it.key })
    }

    /** A preview of an import: per policy what changes in [target] when it is taken over from [source]. */
    data class Preview(
        val source: String?,
        val sourceVersion: String?,
        val policies: List<PolicyChange>,
    )

    /** S4: the policies of an export compared with FCD-basis (added or changed; the rest is the same). */
    fun previewExport(
        target: Fcd,
        source: Fcd,
    ): Preview {
        val names = source.names(Kind.Policy)
        val diff = PolicyDiff.compare(target, source, PolicyDiff.OWNER_PROPERTIES)
        return Preview(
            source.factory?.name,
            source.version,
            diff.policies.filter { it.policy in names && it.change != FcdDiff.REMOVED },
        )
    }

    /**
     * S11: a new FCD-basis compared with a FCD-‹naam›. Added or changed in FCD-basis; removed from FCD-basis only when the
     * policy came from the previous FCD-basis ([previous]); own policies of the owner stay out of it.
     */
    fun previewBasis(
        target: Fcd,
        newBasis: Fcd,
        previous: Fcd?,
    ): Preview {
        val diff = PolicyDiff.compare(target, newBasis, PolicyDiff.OWNER_PROPERTIES)
        val fromBasis = previous?.names(Kind.Policy) ?: emptySet()
        val list =
            diff.policies.filter { c ->
                when (c.change) {
                    FcdDiff.REMOVED -> c.policy in fromBasis
                    else -> true
                }
            }
        return Preview(newBasis.factory?.name, newBasis.version, list)
    }

    /**
     * Takes over the chosen policies from [source] into [target], with what they need (principles, perspectives,
     * the step and the gate). In a FCD-‹naam› the comply or explain of the owner stays as it is.
     * [remove]: policies to remove (S11: removed from FCD-basis).
     */
    fun apply(
        target: Fcd,
        source: Fcd,
        accept: List<String>,
        remove: List<String>,
        owned: Boolean,
    ): Fcd {
        var out = target
        accept.forEach { n ->
            val policy = source.find(Kind.Policy, n) ?: throw EditError("policy '$n' staat niet in het bestand")
            val view = PolicyView.of(source, policy)
            (
                view.principles.mapNotNull { source.find(Kind.Principle, it) } +
                    view.perspectives.mapNotNull { source.find(Kind.Perspective, it) }
            ).filter { out.find(it.kind, it.name) == null }
                .forEach { out = out.put(it.copyWith()) }
            val step = view.steps.firstOrNull()
            if (step != null && out.find(Kind.Step, step) == null) {
                val doc = source.find(Kind.Step, step)!!
                out = out.put(doc.copyWith().with("policy", null))
                val order = source.pipeline?.list("steps").orEmpty()
                if (doc.text("status") != "backlog") {
                    val before = order.take(order.indexOf(step).coerceAtLeast(0)).lastOrNull { out.find(Kind.Step, it) != null }
                    out = Edits.insertInPipeline(out, step, before)
                }
            }
            val gate = view.gates.firstOrNull()
            if (gate != null && out.find(Kind.QualityGate, gate) == null) {
                out =
                    out.put(
                        source
                            .find(Kind.QualityGate, gate)!!
                            .copyWith()
                            .with("policies", emptyList<String>())
                            .with("afterSteps", null),
                    )
            }
            val existing = out.find(Kind.Policy, n)?.let { PolicyView.of(out, it) }
            val edit =
                PolicyEdit(
                    title = view.title,
                    principles = view.principles,
                    perspectives = view.perspectives,
                    step = step,
                    gate = gate,
                    production = view.production,
                    nonNegotiable = view.nonNegotiable,
                    manual = view.manual,
                    approver = view.approver,
                    compliance = existing?.compliance ?: Compliance.COMPLY.wire,
                    explanation = existing?.explanation,
                    replaces = existing?.replaces,
                )
            out = Edits.putPolicy(out, n, edit, create = existing == null, owned = owned)
        }
        // Only what is gone from FCD-basis; a policy that is still in it is not removed this way either.
        remove.firstOrNull { source.find(Kind.Policy, it) != null }?.let { throw EditError("policy '$it' staat nog in FCD-basis") }
        remove.forEach { n ->
            val policy = out.find(Kind.Policy, n) ?: return@forEach
            val steps = PolicyView.of(out, policy).steps
            out = Edits.deletePolicy(out, n)
            // A step that is gone from the source goes with its policy (every step belongs to exactly one policy).
            steps.filter { source.find(Kind.Step, it) == null }.forEach { s ->
                out = out.remove(Kind.Step, s)
                out.pipeline?.let { p ->
                    out =
                        out.put(
                            p.with("steps", p.list("steps").filterNot { it == s }).with("backlog", p.list("backlog").filterNot { it == s }),
                        )
                }
            }
        }
        return out
    }
}
