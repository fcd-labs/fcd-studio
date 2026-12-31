package com.fcd.studio.model

/**
 * The order of the gates and of the policies in each gate (finding F9): the pipeline is built in the order of the policies.
 *
 * Derived, as long as nobody set an order: the gates by their first step in the pipeline, the policies of a gate by their
 * step. Explicit, from the first time someone moves a gate or a policy: `Pipeline.spec.gates` holds the order of the gates
 * and `QualityGate.spec.policies` the order of its policies; the steps of the pipeline then follow from that order.
 */
object Order {
    fun explicit(fcd: Fcd): Boolean = fcd.pipeline?.list("gates")?.isNotEmpty() == true

    fun gates(fcd: Fcd): List<Doc> {
        val all = fcd.of(Kind.QualityGate)
        val steps = fcd.stepsInOrder()
        val index = steps.withIndex().associate { (i, s) -> s.name to i.toDouble() }

        fun first(g: Doc): Double {
            val after = steps.filter { it.text("gate") == g.name }.mapNotNull { index[it.name] }
            val before = g.list("beforeSteps").mapNotNull { index[it]?.minus(0.5) }
            return (after + before).minOrNull() ?: Double.MAX_VALUE
        }
        val derived = all.sortedBy { first(it) }
        if (!explicit(fcd)) return derived
        val named = fcd.pipeline!!.list("gates").mapNotNull { n -> all.find { it.name == n } }
        return named + derived.filterNot { it in named }
    }

    fun policies(
        fcd: Fcd,
        gate: Doc,
    ): List<String> {
        val names = gate.list("policies")
        if (explicit(fcd)) return names
        val index = fcd.stepsInOrder().withIndex().associate { (i, s) -> s.name to i }
        val stepOf = fcd.of(Kind.Step).filter { it.text("policy") != null }.associate { it.text("policy")!! to it.name }
        return names.sortedBy { p -> stepOf[p]?.let { index[it] } ?: Int.MAX_VALUE }
    }

    /** Makes the order explicit, as it is shown now; the first move does this. */
    fun materialize(fcd: Fcd): Fcd {
        if (explicit(fcd)) return fcd
        val gates = gates(fcd)
        val out = fcd.map { d -> if (d.kind == Kind.QualityGate) d.with("policies", policies(fcd, d)) else d }
        val pipeline = out.pipeline ?: newDoc(Kind.Pipeline, "pipeline", "Pipeline").with("steps", emptyList<String>())
        return out.put(pipeline.with("gates", gates.map { it.name }))
    }

    /**
     * With an explicit order: the gates as they exist now, and the steps of the pipeline in the order of the gates and their
     * policies. Steps that belong to no policy in a gate, keep their place after those, in their previous order.
     */
    fun deriveSteps(fcd: Fcd): Fcd {
        if (!explicit(fcd)) return fcd
        val pipeline = fcd.pipeline!!
        val previous = pipeline.list("steps")
        val backlog = pipeline.list("backlog").toSet()
        val position = fcd.stepsInOrder().withIndex().associate { (i, s) -> s.name to i }
        val ordered = mutableListOf<String>()
        // Production comes after the last gate.
        (gates(fcd).map { it.list("policies") } + listOf(fcd.production())).forEach { policies ->
            policies.forEach { p ->
                fcd
                    .of(Kind.Step)
                    .filter { it.text("policy") == p && it.name !in backlog && it.name !in ordered }
                    .sortedBy { position[it.name] ?: Int.MAX_VALUE }
                    .forEach { ordered += it.name }
            }
        }
        val steps = ordered + previous.filterNot { it in ordered }
        return fcd.put(pipeline.with("gates", gates(fcd).map { it.name }).with("steps", steps))
    }
}
