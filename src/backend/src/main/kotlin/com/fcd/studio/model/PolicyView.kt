package com.fcd.studio.model

/** Per policy: comply, explain, or not applicable (with an explain). */
enum class Compliance(
    val wire: String,
) {
    COMPLY("comply"),
    EXPLAIN("explain"),
    NOT_APPLICABLE("not-applicable"),
    ;

    companion object {
        fun of(text: String?): Compliance? = if (text == null) COMPLY else entries.firstOrNull { it.wire == text }
    }
}

data class Explain(
    val reason: String?,
    val decidedBy: String?,
    val until: String?,
)

/**
 * The view is the policy: everything about one policy in one place, derived from the documents.
 * In the file a step refers to its policy and a quality gate to its policies; here they are properties of the policy.
 */
data class PolicyView(
    val name: String,
    val title: String?,
    val principles: List<String>,
    val perspectives: List<String>,
    val steps: List<String>,
    val gates: List<String>,
    /** Holds in production: after the last gate, so without a gate. */
    val production: Boolean,
    val nonNegotiable: Boolean,
    val manual: Boolean,
    val approver: String?,
    val compliance: String,
    val explanation: Explain?,
    val replaces: String?,
) {
    val step: String? get() = steps.singleOrNull()
    val gate: String? get() = gates.singleOrNull()

    /** The properties that a difference (S3, S4, S11) compares, with their Dutch label. */
    fun properties(): Map<String, String> =
        linkedMapOf(
            "titel" to (title ?: ""),
            "principles" to principles.joinToString(", "),
            "perspectieven" to perspectives.joinToString(", "),
            "stap" to steps.joinToString(", "),
            "gate" to (gates + listOfNotNull("productie (geen gate)".takeIf { production })).joinToString(", "),
            "norm" to if (nonNegotiable) "ja" else "nee",
            "handmatig" to if (manual) "ja${approver?.let { ", $it" } ?: ""}" else "nee",
            "comply or explain" to compliance,
            "explain" to (explanation?.let { listOfNotNull(it.reason, it.decidedBy, it.until).joinToString(" · ") } ?: ""),
            "in de plaats van" to (replaces ?: ""),
        )

    companion object {
        fun all(fcd: Fcd): List<PolicyView> = fcd.of(Kind.Policy).map { of(fcd, it) }

        fun of(
            fcd: Fcd,
            policy: Doc,
        ): PolicyView {
            val explanation =
                fcd.of(Kind.Explanation).firstOrNull { it.text("policy") == policy.name }?.let {
                    Explain(it.text("reason"), it.text("decidedBy"), it.text("until"))
                }
            return PolicyView(
                name = policy.name,
                title = policy.title,
                principles = policy.list("principles"),
                perspectives = policy.list("perspectives"),
                steps = fcd.stepsInOrder().filter { it.text("policy") == policy.name }.map { it.name },
                gates = fcd.of(Kind.QualityGate).filter { policy.name in it.list("policies") }.map { it.name },
                production = policy.name in fcd.production(),
                nonNegotiable = policy.bool("nonNegotiable"),
                manual = policy.bool("manual"),
                approver = policy.text("approver"),
                compliance = policy.text("compliance") ?: Compliance.COMPLY.wire,
                explanation = explanation,
                replaces = policy.text("replaces"),
            )
        }
    }
}
