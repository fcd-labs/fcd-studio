package com.fcd.studio.diff

import com.fcd.studio.model.Fcd
import com.fcd.studio.model.Kind
import com.fcd.studio.model.PolicyView

data class PropertyChange(
    val property: String,
    val before: String,
    val after: String,
)

/** What changes for one policy: added, changed or removed, with the properties that differ. */
data class PolicyChange(
    val policy: String,
    val title: String?,
    val change: String,
    val properties: List<PropertyChange>,
)

data class FcdDiff(
    val policies: List<PolicyChange>,
    /** Changes outside the policies: perspectives, principles, steps, gates, the version. */
    val other: List<String>,
) {
    val empty: Boolean get() = policies.isEmpty() && other.isEmpty()

    fun counts(): Map<String, Int> =
        mapOf(
            "added" to policies.count { it.change == ADDED },
            "changed" to policies.count { it.change == CHANGED },
            "removed" to policies.count { it.change == REMOVED },
        )

    companion object {
        const val ADDED = "added"
        const val CHANGED = "changed"
        const val REMOVED = "removed"
    }
}

/** The difference per policy (S3: with the previous version; S4 and S11: with FCD-basis). */
object PolicyDiff {
    /** The properties of an owner (comply or explain): not part of a difference with FCD-basis. */
    val OWNER_PROPERTIES = setOf("comply or explain", "explain", "in de plaats van")

    fun compare(
        before: Fcd,
        after: Fcd,
        ignore: Set<String> = emptySet(),
    ): FcdDiff {
        val a = PolicyView.all(before).associateBy { it.name }
        val b = PolicyView.all(after).associateBy { it.name }
        val changes = mutableListOf<PolicyChange>()
        // The order of the new file, then what was removed.
        b.values.forEach { p ->
            val old = a[p.name]
            if (old == null) {
                changes += PolicyChange(p.name, p.title, FcdDiff.ADDED, props(null, p, ignore))
            } else {
                val diff = props(old, p, ignore)
                if (diff.isNotEmpty()) changes += PolicyChange(p.name, p.title, FcdDiff.CHANGED, diff)
            }
        }
        a.values.filter { it.name !in b }.forEach { changes += PolicyChange(it.name, it.title, FcdDiff.REMOVED, props(it, null, ignore)) }
        return FcdDiff(changes, other(before, after))
    }

    private fun props(
        old: PolicyView?,
        new: PolicyView?,
        ignore: Set<String>,
    ): List<PropertyChange> {
        val x = old?.properties().orEmpty()
        val y = new?.properties().orEmpty()
        return (x.keys + y.keys).distinct().filterNot { it in ignore }.mapNotNull { k ->
            val before = x[k].orEmpty()
            val after = y[k].orEmpty()
            if (before == after) null else PropertyChange(k, before, after)
        }
    }

    private fun other(
        before: Fcd,
        after: Fcd,
    ): List<String> {
        val out = mutableListOf<String>()
        val labels =
            mapOf(Kind.Perspective to "perspectief", Kind.Principle to "principle", Kind.Step to "stap", Kind.QualityGate to "gate")
        labels.forEach { (kind, label) ->
            val a = before.of(kind).associateBy { it.name }
            val b = after.of(kind).associateBy { it.name }
            b.values.filter { it.name !in a }.forEach { out += "$label ${it.label} toegevoegd" }
            a.values.filter { it.name !in b }.forEach { out += "$label ${it.label} verwijderd" }
            b.values.filter { it.name in a }.forEach { d ->
                val o = a.getValue(d.name)
                val keep =
                    if (kind ==
                        Kind.QualityGate
                    ) {
                        setOf("policies", "afterSteps")
                    } else if (kind == Kind.Step) {
                        setOf("policy", "gate")
                    } else {
                        emptySet()
                    }
                val x = o.spec.deepCopy().also { s -> keep.forEach { s.remove(it) } }
                val y = d.spec.deepCopy().also { s -> keep.forEach { s.remove(it) } }
                if (o.title != d.title || x != y) out += "$label ${d.label} gewijzigd"
            }
        }
        val oldOrder = before.pipeline?.list("steps").orEmpty()
        val newOrder = after.pipeline?.list("steps").orEmpty()
        if (oldOrder.filter { it in newOrder } != newOrder.filter { it in oldOrder }) out += "volgorde van de stappen gewijzigd"
        return out
    }
}
