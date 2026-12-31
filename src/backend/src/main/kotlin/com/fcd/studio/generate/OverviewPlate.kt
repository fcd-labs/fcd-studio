package com.fcd.studio.generate

import com.fcd.studio.check.Finding
import com.fcd.studio.generate.Svg.Companion.BG
import com.fcd.studio.generate.Svg.Companion.C_EXPLAIN
import com.fcd.studio.generate.Svg.Companion.C_GAP
import com.fcd.studio.generate.Svg.Companion.C_MANUAL
import com.fcd.studio.generate.Svg.Companion.C_NORM
import com.fcd.studio.generate.Svg.Companion.C_STEP
import com.fcd.studio.generate.Svg.Companion.INK
import com.fcd.studio.generate.Svg.Companion.MUTED
import com.fcd.studio.generate.Svg.Companion.PCOLORS
import com.fcd.studio.generate.Svg.Companion.RULE
import com.fcd.studio.generate.Svg.Companion.esc
import com.fcd.studio.generate.Svg.Companion.f
import com.fcd.studio.generate.Svg.Companion.rectString
import com.fcd.studio.generate.Svg.Companion.tw
import com.fcd.studio.generate.Svg.Companion.wrap
import com.fcd.studio.model.Compliance
import com.fcd.studio.model.Doc
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.Kind
import com.fcd.studio.model.Order
import com.fcd.studio.model.PolicyView

/**
 * The canvas of the Overzichtsplaat: one canvas for FCD-basis and every FCD-‹naam›, with other content.
 * A changed version of the basisplaat: the pipeline is a line with the steps as numbered balls and the gates as stops. An arrow
 * leads from each gate to its policies, with their explains; a policy has the ball of its step. Then the policies that are not
 * applicable, which fold in and out in the plate itself.
 * Gone, as follows from the model: the column "Zonder quality gate", the separate labels "keuze" and steps without a policy.
 */
class OverviewPlate(
    private val fcd: Fcd,
    private val heading: String,
    private val source: String,
    private val owned: Boolean,
    /** A preview from the concept: drawn even when it is not right and complete, with what is wrong. Not written. */
    private val findings: List<Finding>? = null,
) {
    private val w = WIDTH
    private val ax = 60.0
    private val aw = w - 120.0
    private val svg = Svg()

    private val pers = fcd.of(Kind.Perspective)
    private val prins = fcd.of(Kind.Principle).associateBy { it.name }
    private val gates = fcd.of(Kind.QualityGate)
    private val gateTitle = gates.associate { it.name to it.label }
    private val stepsByName = fcd.of(Kind.Step).associateBy { it.name }
    private val order =
        fcd.pipeline
            ?.list("steps")
            .orEmpty()
            .filter { stepsByName[it] != null && stepsByName[it]?.text("status") != "backlog" && stepsByName[it]?.text("policy") != null }
    private val num = order.withIndex().associate { (i, n) -> n to i + 1 }
    private val pcol =
        pers.filterNot { it.bool("placeholder") }.withIndex().associate { (i, p) -> p.name to PCOLORS[i % PCOLORS.size] }
    private val views = PolicyView.all(fcd)
    private val policyTitle = views.associate { it.name to (it.title ?: it.name) }
    private val applicable = views.filter { !owned || it.compliance != Compliance.NOT_APPLICABLE.wire }
    private val notApplicable = views.filter { owned && it.compliance == Compliance.NOT_APPLICABLE.wire }

    fun render(): String {
        var y = header()
        y = perspectives(y + 40)
        y = pipelineAndPolicies(y + 40)
        y = findingsBlock(y)
        val closed = y
        y = notApplicable(y + 40)
        val open = if (notApplicable.isEmpty()) closed + 50 else y + 50
        val closedH = if (notApplicable.isEmpty()) open else closed + 40 + 110 + 50
        val extra =
            if (notApplicable.isEmpty()) {
                ""
            } else {
                " data-h-open=\"${open.toInt()}\" data-h-closed=\"${closedH.toInt()}\""
            }
        if (notApplicable.isNotEmpty()) svg.add(SCRIPT)
        return svg.render(w, open.toInt(), extra)
    }

    private fun header(): Double {
        svg.icon(ax, 52.0, 120.0)
        svg.text(ax + 148, 112.0, heading, 68, true)
        svg.text(ax + 150, 162.0, source, 28, false, if (findings != null) C_NORM else MUTED)
        if (findings != null) {
            val badge = "VOORBEELD  ·  ${findings.size} bevindingen  ·  niet gegenereerd"
            val bw = tw(badge, 30, true) + 48
            svg.add(rectString(ax + aw - bw, 64.0, bw, 64.0, C_NORM, 14))
            svg.text(ax + aw - bw / 2, 107.0, badge, 30, true, "#FFFFFF", "middle")
        }
        var x = ax
        val counts =
            mutableListOf(
                applicable.size to "policies",
                prins.size to "principles",
                pers.size to "perspectieven",
                gates.size to "quality gates",
                order.size to "stappen",
            )
        if (owned) {
            counts += views.count { it.compliance == Compliance.EXPLAIN.wire } to "explains"
            counts += notApplicable.size to "niet van toepassing"
        }
        counts += views.count { it.nonNegotiable } to "normen"
        counts.forEach { (n, s) ->
            svg.text(x, 236.0, n.toString(), 44, true)
            x += tw(n.toString(), 44, true) + 12
            svg.text(x, 236.0, s, 28, false, MUTED)
            x += tw(s, 28) + 48
        }
        return 250.0
    }

    private fun perspectives(top: Double): Double {
        val bg = svg.mark()
        val label = "Perspectieven (${pers.size})"
        svg.text(ax + 36, top + 62, label, 36, true)
        svg.text(ax + 36 + tw(label, 36, true) + 24, top + 60, "de view op een policy; een policy heeft er één of meer", 24, false, MUTED)
        var x = ax + 36
        var y = top + 100
        pers.forEach { p ->
            val d = p.text("description")
            val cw = tw(p.label, 22, true) + 28 + (if (d != null) tw(d, 22) + 16 else 0.0)
            if (x + cw > ax + aw - 36) {
                x = ax + 36
                y += 56
            }
            var used =
                if (p.bool(
                        "placeholder",
                    )
                ) {
                    svg.chip(x, y, p.label, C_GAP, 22, dashed = true)
                } else {
                    svg.chip(x, y, p.label, pcol.getValue(p.name), 22)
                }
            if (d != null) {
                svg.text(x + used + 12, y + 27, d, 22, false, MUTED)
                used += tw(d, 22) + 12
            }
            x += used + 36
        }
        val h = y + 72 - top
        svg.set(bg, rectString(ax, top, aw, h, "#FFFFFF", 24))
        return top + h
    }

    /**
     * A column of the plate: a gate with its steps in the pipeline and its policies. The pipeline and the policies have the
     * same columns, so the arrow of a gate goes straight down to its policies. Production is the last column: no gate, since
     * a gate decides whether you may go on. The other column without a gate is only in a preview, as a finding.
     */
    private data class Column(
        val gate: Doc?,
        val label: String,
        val steps: List<String>,
        val policies: List<PolicyView>,
        val production: Boolean = false,
    )

    private val columns: List<Column> by lazy {
        // The gates and their policies in the order of FCD-studio (F9): set by the owner, or derived from the steps.
        val perGate =
            Order
                .gates(fcd)
                .map { g ->
                    val rank = Order.policies(fcd, g).withIndex().associate { (i, n) -> n to i }
                    Column(
                        g,
                        g.label,
                        order.filter { stepsByName.getValue(it).text("gate") == g.name },
                        applicable.filter { it.gate == g.name }.sortedBy { rank[it.name] ?: Int.MAX_VALUE },
                    )
                }
        val inProduction = fcd.production().mapNotNull { n -> applicable.find { it.name == n && it.gates.isEmpty() } }
        val (last, loose) =
            order
                .filter { stepsByName.getValue(it).text("gate") !in gateTitle }
                .partition { stepsByName.getValue(it).text("policy") in fcd.production() }
        val production = Column(null, "Productie", last, inProduction, production = true)
        val rest = Column(null, "Zonder gate (bevinding)", loose, withoutGate())
        (perGate + production + rest).filter { it.steps.isNotEmpty() || it.policies.isNotEmpty() }
    }

    /** At most [MAX_COLUMNS] gates next to each other, divided as evenly as possible: 8 gates become 4 and 4. */
    private val columnRows: List<List<Column>> by lazy {
        val rows = (columns.size + MAX_COLUMNS - 1) / MAX_COLUMNS
        var from = 0
        (0 until rows).map { r ->
            val n = columns.size / rows + (if (r < columns.size % rows) 1 else 0)
            columns.subList(from, from + n).also { from += n }
        }
    }
    private val cg = 28.0
    private val cw: Double by lazy {
        val nc = columnRows.firstOrNull()?.size ?: 1
        (aw - 72 - cg * (nc - 1)) / nc
    }

    private fun columnX(i: Int) = ax + 36 + i * (cw + cg)

    /** The pipeline and the policies in one block: each row of gates with its policies right below it. */
    private fun pipelineAndPolicies(top: Double): Double {
        val bg = svg.mark()
        val label = "Pipeline en policies (${applicable.size})"
        val x = ax + 36 + tw(label, 36, true) + 24
        svg.text(ax + 36, top + 62, label, 36, true)
        svg.text(
            x,
            top + 60,
            "een bol op de lijn is een stap, met zijn nummer; op de policy staat de bol van zijn stap  ·  " +
                "een ruit is een gate: je gaat pas verder als alles ervoor groen is" +
                if (columns.any { it.production }) "  ·  Productie heeft geen gate: daar ben je al" else "",
            24,
            false,
            MUTED,
        )
        svg.text(
            x,
            top + 96,
            "P: het principle (het waarom)  ·  gekleurd: de perspectieven  ·  NORM: de policy is een norm  ·  " +
                "gestippelde bol: de stap staat in de backlog" + if (owned) "  ·  met de explains" else "",
            24,
            false,
            MUTED,
        )
        var y = top + 140
        columnRows.forEachIndexed { r, row ->
            if (r > 0) y += 60
            y = policyRow(row, pipelineRow(row, y, first = r == 0))
        }
        y = circle(y)
        val h = y - top + 36
        svg.set(bg, rectString(ax, top, aw, h, "#FFFFFF", 24))
        return top + h
    }

    /**
     * The circle of FCD: intent, delivery, product, learning, and intent again. What production teaches, goes from there under
     * the policies and along the left side, back to the start of the pipeline. Only with policies in production.
     */
    private fun circle(top: Double): Double {
        val (x, from) = production ?: return top
        val y = top + 50
        val left = ax + 14
        svg.add(
            "<path class=\"circle\" d=\"M${f(x)},${f(from)} V${f(y)} H${f(left)} V${f(start)} H${f(columnX(0) - 12)}\" " +
                "fill=\"none\" stroke=\"$C_STEP\" stroke-width=\"6\" stroke-linejoin=\"round\"/>",
        )
        svg.add("<path d=\"M${f(columnX(0) - 14)},${f(start - 15)} l20,15 l-20,15 z\" fill=\"$C_STEP\"/>")
        val label = "leren  →  nieuwe intent"
        val lw = tw(label, 30, true) + 48
        val lx = (left + x) / 2
        svg.add(rectString(lx - lw / 2, y - 28, lw, 56.0, "#FFFFFF", 28, C_STEP, 3.0))
        svg.text(lx, y + 10, label, 30, true, C_STEP, "middle")
        return y + 30
    }

    /** Where the circle leaves production (x, y), and where it comes back: the start of the line of the pipeline. */
    private var production: Pair<Double, Double>? = null
    private var start = 0.0

    /** The ball of a step, the same on the line and on the policy. Without a number: the step is in the backlog. */
    private fun ball(
        x: Double,
        y: Double,
        n: Int?,
        r: Double = BALL,
        off: Boolean = false,
    ) {
        val (fill, color) =
            when {
                n == null -> "#FFFFFF" to C_GAP
                off -> "#FFFFFF" to MUTED
                else -> STEP_FILL to C_STEP
            }
        val dash = if (n == null) " stroke-dasharray=\"6 5\"" else ""
        svg.add(
            "<circle class=\"step\" cx=\"${f(x)}\" cy=\"${f(y)}\" r=\"${f(r)}\" fill=\"$fill\" stroke=\"$color\" " +
                "stroke-width=\"2.5\"$dash/>",
        )
        val size = minOf(24, r.toInt())
        if (n != null) svg.text(x, y + size * 0.36, "$n", size, true, color, "middle")
    }

    /** Which steps are before a gate: "Stap 2 t/m 6", or only how many when they are spread over the pipeline. */
    private fun range(steps: List<String>): String {
        val n = steps.map { num.getValue(it) }
        return when {
            n.isEmpty() -> ""
            n.size == 1 -> "Stap ${n.first()}"
            n.last() - n.first() != n.size - 1 -> "${n.size} stappen"
            n.size == 2 -> "Stap ${n.first()} en ${n.last()}"
            else -> "Stap ${n.first()} t/m ${n.last()}"
        }
    }

    /** The line with the steps and the gates; returns the top of the policies, where the arrows of the gates end. */
    private fun pipelineRow(
        row: List<Column>,
        top: Double,
        first: Boolean,
    ): Double {
        val fs = 26
        val lh = 34
        val ranges = row.map { range(it.steps) }
        val titles = row.mapIndexed { i, c -> wrap(c.label, 30, true, cw - tw(ranges[i], 24) - 40) }
        val line = top + titles.maxOf { it.size } * 36 + 40
        val end = columnX(row.lastIndex) + cw - GATE
        svg.rect(columnX(0), line - 3, end - columnX(0), 6.0, LINE)
        if (first) start = line
        if (!first) svg.add("<path d=\"M${f(columnX(0) - 14)},${f(line - 15)} l20,15 l-20,15 z\" fill=\"$INK\"/>")
        var bottom = line + 80
        row.forEachIndexed { i, c ->
            val x = columnX(i)
            val right = x + cw
            svg.text(x, line - 46, ranges[i], 24, false, MUTED)
            titles[i].forEachIndexed { k, t ->
                svg.text(right, line - 46 - (titles[i].size - 1 - k) * 36, t, 30, true, if (c.gate == null && !c.production) C_NORM else INK, "end")
            }
            // Many steps before one gate: the balls get closer and smaller, so they stay before the gate.
            val gap = minOf(110.0, (cw - 2 * GATE - 60) / maxOf(1, c.steps.size))
            val r = minOf(BALL, gap * 0.42)
            var y = line + 80
            c.steps.forEachIndexed { k, n ->
                val st = stepsByName.getValue(n)
                val off = notApplicable.any { it.name == st.text("policy") }
                ball(x + 36 + k * gap, line, num[n], r, off)
                svg.text(x + 44, y, "${num[n]}", fs, true, if (off) MUTED else C_STEP, "end")
                wrap(st.label + (if (off) " (niet van toepassing)" else ""), fs, false, cw - 120).forEach { l ->
                    svg.text(x + 60, y, l, fs, false, if (off) MUTED else INK)
                    y += lh
                }
                y += 8
            }
            if (c.steps.isEmpty()) {
                svg.text(x + 14, y, "stappen in de backlog", 22, false, C_GAP)
                y += lh
            }
            bottom = maxOf(bottom, y)
        }
        bottom += 20
        row.forEachIndexed { i, c ->
            if (c.gate == null) return@forEachIndexed
            val gx = columnX(i) + cw - GATE
            svg.rect(gx - 3, line, 6.0, bottom - 20 - line, INK)
            svg.add("<path class=\"gate-link\" d=\"M${f(gx - 15)},${f(bottom - 24)} h30 l-15,22 z\" fill=\"$INK\"/>")
            svg.diamond(gx, line, GATE.toInt())
        }
        return bottom
    }

    private val tfs = 25
    private val tlh = 32

    /** The card of a policy; returns its height. */
    private fun card(
        p: PolicyView,
        x: Double,
        y: Double,
        cw: Double,
        draw: Boolean,
    ): Double {
        val pad = 20.0
        val iw = cw - 2 * pad
        val start = svg.size
        var yy = y + pad + 24
        // The step first: its ball leads from the pipeline to this policy.
        p.steps.forEach { n ->
            val st: Doc = stepsByName.getValue(n)
            val level = if (st.text("level") == "container") " · per container" else ""
            val s = (if (n in num) "Stap: ${st.label}" else "Stap in de backlog: ${st.label}") + level
            if (draw) ball(x + pad + BALL, yy + 2, num[n])
            val ls = wrap(s, 22, true, iw - 2 * BALL - 14)
            ls.forEachIndexed { k, l ->
                if (draw) svg.text(x + pad + 2 * BALL + 14, yy + 10 + k * 28, l, 22, true, if (n in num) C_STEP else C_GAP)
            }
            yy += ls.size * 28 + 34
        }
        // Badges: norm and explain, so an explain on a norm stands out.
        val badges = p.nonNegotiable || p.manual || (owned && p.compliance == Compliance.EXPLAIN.wire)
        if (badges) yy += 4
        var bx = x + pad
        if (p.nonNegotiable) {
            if (draw) bx += svg.chip(bx, yy - 22, "NORM", C_NORM, 16, solid = true) + 8 else bx += tw("NORM", 16, true) + 36
        }
        if (owned && p.compliance == Compliance.EXPLAIN.wire) {
            if (draw) bx += svg.chip(bx, yy - 22, "EXPLAIN", C_EXPLAIN, 16, solid = true) + 8 else bx += tw("EXPLAIN", 16, true) + 36
        }
        // F10: a human checks this policy; the pipeline waits.
        if (p.manual) {
            val label = "HANDMATIG" + (p.approver?.let { " · $it" } ?: "")
            if (draw) svg.chip(bx, yy - 22, label, C_MANUAL, 16)
        }
        if (badges) yy += 44
        val tl = wrap(p.title ?: p.name, tfs, true, iw)
        if (draw) tl.forEachIndexed { k, l -> svg.text(x + pad, yy + k * tlh, l, tfs, true) }
        yy += tl.size * tlh + 6
        p.principles.forEach { pr ->
            val st = prins[pr]?.text("statement") ?: pr
            val ls = wrap(st, 20, false, iw - 64)
            val h = ls.size * 26 + 14.0
            if (draw) {
                svg.add("<g class=\"principle\" data-name=\"${esc(pr)}\">")
                svg.rect(x + pad, yy, iw, h, BG, 10)
                svg.text(x + pad + 14, yy + 25, "P", 17, true, MUTED)
                ls.forEachIndexed { k, l -> svg.text(x + pad + 40, yy + 25 + k * 26, l, 20) }
                svg.add("</g>")
            }
            yy += h + 8
        }
        var xx = x + pad
        yy += 4
        p.perspectives.forEach { q ->
            val s = pers.firstOrNull { it.name == q }?.label ?: q
            val cwid = tw(s, 18, true) + 26
            if (xx + cwid > x + pad + iw) {
                xx = x + pad
                yy += 40
            }
            if (draw) svg.chip(xx, yy, s, pcol[q] ?: MUTED, 18)
            xx += cwid + 8
        }
        yy += 40
        val e = p.explanation
        if (owned && e != null && p.compliance == Compliance.EXPLAIN.wire) {
            val ls = wrap(e.reason ?: "", 20, false, iw - 28)
            val meta = listOfNotNull(e.decidedBy?.let { "besloten door $it" }, e.until?.let { "tot $it" }).joinToString("  ·  ")
            val h = 20 + ls.size * 26 + (if (meta.isNotEmpty()) 30 else 0) + 10.0
            if (draw) {
                svg.rect(x + pad, yy + 4, iw, h, C_EXPLAIN + "14", 10, C_EXPLAIN, 1.5)
                ls.forEachIndexed { k, l -> svg.text(x + pad + 14, yy + 30 + k * 26, l, 20) }
                if (meta.isNotEmpty()) svg.text(x + pad + 14, yy + 30 + ls.size * 26 + 4, meta, 18, true, C_EXPLAIN)
            }
            yy += h + 12
        }
        val h = yy - y + pad - 8
        if (draw) svg.insert(start, rectString(x, y, cw, h, "#FFFFFF", 14, if (p.nonNegotiable) C_NORM else RULE, 2.0))
        return h
    }

    private fun stepIndex(p: PolicyView): Int {
        val all = fcd.stepsInOrder().map { it.name }
        return p.step?.let { all.indexOf(it) }?.takeIf { it >= 0 } ?: Int.MAX_VALUE
    }

    private fun policyRow(
        row: List<Column>,
        top: Double,
    ): Double {
        var bottom = top
        row.forEachIndexed { i, c ->
            val x = columnX(i)
            var y = top
            val hdr = svg.mark()
            if (!c.production) svg.diamond(x + 26, y + 40)
            val count = if (c.policies.size == 1) "1 policy" else "${c.policies.size} policies"
            val header =
                when {
                    c.production -> "In productie ${if (c.policies.size == 1) "geldt" else "gelden"} $count"
                    c.gate == null -> "${c.label}: $count"
                    else -> "${c.label} controleert $count"
                }
            val title = wrap(header, 30, true, cw - 70)
            title.forEachIndexed { k, l -> svg.text(x + if (c.production) 20 else 50, y + 49 + k * 36, l, 30, true) }
            y += (title.size - 1) * 36
            c.gate?.text("approver")?.let { svg.text(x + 20, y + 84, "goedkeurder (van vóór F10): $it", 20, false, MUTED) }
            y += 104
            c.policies.forEach { p -> y += card(p, x + 12, y, cw - 24, true) + 18 }
            svg.set(hdr, rectString(x, top, cw, y - top, BG, 18))
            if (c.production) production = x + cw / 2 to y
            bottom = maxOf(bottom, y)
        }
        return bottom
    }

    /** Only in a preview: the policies without a (known) gate, a finding, in a column of their own. */
    private fun withoutGate(): List<PolicyView> {
        if (findings == null) return emptyList()
        val known = gates.map { it.name }.toSet()
        return applicable.filter { !it.production && (it.gate == null || it.gate !in known) }.sortedBy { stepIndex(it) }
    }

    /** Only in a preview: what is wrong, per rule, so the plate shows why it cannot be generated yet. */
    private fun findingsBlock(top: Double): Double {
        if (findings.isNullOrEmpty()) return top
        val y0 = top + 40
        val bg = svg.mark()
        val label = "Bevindingen (${findings.size})"
        svg.text(ax + 36, y0 + 62, label, 36, true, C_NORM)
        svg.text(
            ax + 36 + tw(label, 36, true) + 24,
            y0 + 60,
            "wat niet klopt (S2); pas als alles klopt, genereert FCD-studio",
            24,
            false,
            MUTED,
        )
        val nc = 3
        val cg = 28.0
        val cw = (aw - 72 - cg * (nc - 1)) / nc
        val ys = DoubleArray(nc) { y0 + 110 }
        findings.forEachIndexed { i, fd ->
            val c = i % nc
            val x = ax + 36 + c * (cw + cg)
            wrap("✗ ${fd.message}", 22, false, cw - 20).forEach { line ->
                ys[c] += 30
                svg.text(x, ys[c], line, 22, false, INK)
            }
            ys[c] += 8
        }
        val h = ys.max() - y0 + 30
        svg.set(bg, rectString(ax, y0, aw, h, "#FFFFFF", 24, C_NORM, 2.0))
        return y0 + h
    }

    /** The policies that are not applicable, with their explain; they fold in and out in the plate itself. */
    private fun notApplicable(top: Double): Double {
        if (notApplicable.isEmpty()) return top
        val bg = svg.mark()
        val label = "Niet van toepassing (${notApplicable.size})"
        svg.add("<g id=\"nvt-toggle\" style=\"cursor:pointer\">")
        svg.text(ax + 36, top + 62, "▾ $label", 36, true)
        svg.text(ax + 36 + tw("▾ $label", 36, true) + 24, top + 60, "klik om in of uit te klappen  ·  met de explain", 24, false, MUTED)
        svg.add("</g>")
        svg.add("<g id=\"nvt\">")
        val nc = 4
        val cg = 28.0
        val cw = (aw - 72 - cg * (nc - 1)) / nc
        val ys = DoubleArray(nc) { top + 110 }
        notApplicable.forEach { p ->
            val i = ys.indices.minBy { ys[it] }
            val x = ax + 36 + i * (cw + cg)
            ys[i] += naCard(p, x, ys[i], cw) + 18
        }
        svg.add("</g>")
        val h = ys.max() - top + 18
        svg.set(bg, rectString(ax, top, aw, h, "#FFFFFF", 24))
        return top + h
    }

    private fun naCard(
        p: PolicyView,
        x: Double,
        y: Double,
        cw: Double,
    ): Double {
        val pad = 20.0
        val iw = cw - 2 * pad
        val start = svg.size
        var yy = y + pad + 24
        if (p.nonNegotiable) {
            svg.chip(x + pad, yy - 22, "NORM", C_NORM, 16, solid = true)
            yy += 40
        }
        val tl = wrap(p.title ?: p.name, 23, true, iw)
        tl.forEachIndexed { k, l -> svg.text(x + pad, yy + k * 30, l, 23, true, MUTED) }
        yy += tl.size * 30 + 4
        val e = p.explanation
        wrap(e?.reason ?: "", 20, false, iw).forEach { l ->
            svg.text(x + pad, yy + 22, l, 20)
            yy += 26
        }
        val meta = listOfNotNull(e?.decidedBy?.let { "besloten door $it" }, e?.until?.let { "tot $it" }).joinToString("  ·  ")
        if (meta.isNotEmpty()) {
            svg.text(x + pad, yy + 26, meta, 18, true, MUTED)
            yy += 32
        }
        views.filter { it.replaces == p.name }.forEach { r ->
            wrap("In de plaats: ${r.title ?: r.name}", 18, true, iw).forEach { l ->
                svg.text(x + pad, yy + 26, l, 18, true, INK)
                yy += 26
            }
            yy += 6
        }
        val h = yy - y + pad
        svg.insert(start, rectString(x, y, cw, h, BG, 14, RULE, 2.0, "8 6"))
        return h
    }

    companion object {
        /** Landscape: six gates and production next to each other fit on one A4 or A3. */
        const val WIDTH = 5200

        /** More columns next to each other make the cards too narrow to read. */
        const val MAX_COLUMNS = 7
        private const val LINE = "#9AA3B0"
        private const val STEP_FILL = "#DCE9F8"

        /** The radius of the ball of a step, and of the stop of a gate. */
        private const val BALL = 24.0
        private const val GATE = 24.0

        /** Folds the policies that are not applicable in and out, when the plate is opened as SVG (not as an image). */
        const val SCRIPT =
            "<script><![CDATA[(function(){var s=document.documentElement,g=document.getElementById('nvt')," +
                "t=document.getElementById('nvt-toggle');if(!g||!t)return;t.addEventListener('click',function(){" +
                "var open=g.style.display==='none';g.style.display=open?'':'none';" +
                "var h=open?s.getAttribute('data-h-open'):s.getAttribute('data-h-closed');" +
                "s.setAttribute('height',h);s.setAttribute('viewBox','0 0 $WIDTH '+h);});})();]]></script>"
    }
}
