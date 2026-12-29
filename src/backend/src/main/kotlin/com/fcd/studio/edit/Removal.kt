package com.fcd.studio.edit

import com.fcd.studio.model.Doc
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.Kind

/** Nothing is removed (422): [blocked] says per name why it cannot go. */
class InUse(
    val blocked: Map<String, String>,
) : EditError("niets verwijderd: " + blocked.entries.joinToString("; ") { (name, why) -> "'$name' $why" })

/**
 * Removing policies and master data: what is still in use stays, for one and for many at once.
 * This is the only place of that rule; the screen only shows the outcome ([blocked], in the state as usedBy).
 */
object Removal {
    const val MAX = 100

    /** What can be removed, as the path of the contract calls it. */
    val KINDS: Map<String, Kind> =
        linkedMapOf(
            "policies" to Kind.Policy,
            "perspectives" to Kind.Perspective,
            "principles" to Kind.Principle,
            "gates" to Kind.QualityGate,
            "steps" to Kind.Step,
        )

    /**
     * Why [doc] cannot be removed; null when it can. [mayRemove]: whether a policy may go at all; in a FCD-‹naam› only an
     * own policy may, one of FCD-basis becomes not applicable, with an explain.
     */
    fun blocked(
        fcd: Fcd,
        doc: Doc,
        mayRemove: (String) -> Boolean,
    ): String? {
        val policies = fcd.of(Kind.Policy)
        val name = doc.name
        val reasons =
            when (doc.kind) {
                Kind.Policy ->
                    listOfNotNull(
                        if (mayRemove(name)) null else "komt uit FCD-basis: kies niet van toepassing",
                        policies.filter { it.text("replaces") == name && it.name != name }.takeIf { it.isNotEmpty() }?.let {
                            "heeft een policy die ervoor in de plaats staat: ${titles(it)}"
                        },
                    )
                Kind.Perspective -> listOfNotNull(usedBy(policies.filter { name in it.list("perspectives") }))
                Kind.Principle ->
                    listOfNotNull(
                        usedBy(policies.filter { name in it.list("principles") }),
                        fcd.of(Kind.Principle).filter { name in it.list("partOf") && it.name != name }.takeIf { it.isNotEmpty() }?.let {
                            "heeft een principle eronder: ${titles(it)}"
                        },
                    )
                Kind.QualityGate -> listOfNotNull(usedBy(policies.filter { it.name in doc.list("policies") }))
                Kind.Step -> listOfNotNull(usedBy(policies.filter { it.name == doc.text("policy") }))
                else -> listOf("kan niet verwijderd worden")
            }
        return reasons.takeIf { it.isNotEmpty() }?.joinToString(", en ")
    }

    /** All of [names] or nothing. */
    fun remove(
        fcd: Fcd,
        kind: Kind,
        names: List<String>,
        mayRemove: (String) -> Boolean,
    ): Fcd {
        val docs = names.map { fcd.find(kind, it) ?: throw EditError("niets verwijderd: '$it' bestaat niet") }
        val blocked = docs.mapNotNull { d -> blocked(fcd, d, mayRemove)?.let { d.name to it } }.toMap()
        if (blocked.isNotEmpty()) throw InUse(blocked)
        return names.fold(fcd) { out, n ->
            when (kind) {
                Kind.Policy -> Edits.deletePolicy(out, n)
                Kind.Perspective -> Edits.deletePerspective(out, n)
                Kind.Principle -> Edits.deletePrinciple(out, n)
                Kind.QualityGate -> Edits.deleteGate(out, n)
                Kind.Step -> Edits.deleteStep(out, n)
                else -> throw EditError("$kind kan niet verwijderd worden")
            }
        }
    }

    private fun usedBy(policies: List<Doc>): String? =
        when (policies.size) {
            0 -> null
            1 -> "in gebruik door 1 policy: ${titles(policies)}"
            else -> "in gebruik door ${policies.size} policies: ${titles(policies)}"
        }

    private fun titles(docs: List<Doc>): String =
        docs.take(3).joinToString(", ") { "\"${it.title ?: it.name}\"" } + if (docs.size > 3) " en ${docs.size - 3} meer" else ""
}
