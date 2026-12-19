package com.fcd.studio.generate

import com.fcd.studio.check.Finding
import com.fcd.studio.generate.Svg.Companion.BG
import com.fcd.studio.generate.Svg.Companion.C_EXPLAIN
import com.fcd.studio.generate.Svg.Companion.C_GAP
import com.fcd.studio.generate.Svg.Companion.C_MANUAL
import com.fcd.studio.generate.Svg.Companion.C_NORM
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
import com.fcd.studio.model.newDoc

/**
 * The canvas of the Overzichtsplaat: one canvas for FCD-basis and every FCD-‹naam›, with other content.
 * A changed version of the basisplaat: the pipeline gets more room; the policies are sorted by step and gate,
 * with their explains; then the policies that are not applicable, which fold in and out in the plate itself.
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
    private val w = 3840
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
    private val backlog = fcd.stepsInOrder().filter { it.text("status") == "backlog" && it.text("policy") != null }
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
        y = pipeline(y + 40)
        y = policies(y + 40)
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

    private fun pipeline(top: Double): Double {
        val sfs = 24
        val pfs = 18
        val gap = 16.0
        // Items in order: a gate of a human before its steps, then the step.
        val items = mutableListOf<Pair<String, String>>()
        order.forEach { n ->
            gates.forEach { g ->
                if (n in g.list("beforeSteps") && stepsByName[n]?.text("gate") != g.name) items += "gate" to g.name
            }
            items += "step" to n
        }

        fun iw(it: Pair<String, String>): Double =
            if (it.first == "gate") {
                tw(gateTitle.getValue(it.second), sfs, true) + 60
            } else {
                maxOf(tw("${num[it.second]}. ${stepsByName.getValue(it.second).label}", sfs, true) + 32, 220.0)
            }
        val tot = items.sumOf { iw(it) } + gap * (items.size - 1).coerceAtLeast(0)
        val scale = if (tot > 0) (aw - 72) / tot else 1.0
        // Room for the titles of the policies under the steps.
        val lines =
            items.filter { it.first == "step" }.maxOfOrNull { (_, n) ->
                val p = stepsByName.getValue(n).text("policy")
                wrap(policyTitle[p] ?: "", pfs, false, iw("step" to n) * scale - 16).size.coerceAtMost(4)
            } ?: 0
        val sh = 300.0 + lines * 24 + (if (backlog.isNotEmpty()) 90 else 0)
        svg.rect(ax, top, aw, sh, "#FFFFFF", 24)
        svg.text(ax + 36, top + 62, "Pipeline", 36, true)
        svg.text(
            ax + 36 + tw("Pipeline", 36, true) + 24,
            top + 60,
            "de stappen in volgorde; elke stap hoort bij precies één policy, elke policy bij precies één gate",
            24,
            false,
            MUTED,
        )
        var x = ax + 36
        val by0 = top + 140
        val pos = mutableMapOf<String, Pair<Double, Double>>()
        var lvl: String? = null
        items.forEach { it ->
            val wi = iw(it) * scale
            if (it.first == "gate") {
                svg.diamond(x + 20, by0 + 32)
                svg.text(x + 42, by0 + 40, gateTitle.getValue(it.second), sfs, true)
            } else {
                val st = stepsByName.getValue(it.second)
                val l = st.text("level") ?: "subProduct"
                if (l != lvl) {
                    svg.text(x + 2, by0 - 16, if (l == "container") "PER CONTAINER" else "HET SUBPRODUCT", 17, true, MUTED, ls = 2)
                    lvl = l
                }
                svg.rect(x, by0, wi, 64.0, "#FFFFFF", 12, INK, 2.0)
                svg.text(x + wi / 2, by0 + 41, "${num[it.second]}. ${st.label}", sfs, true, INK, "middle")
                val p = st.text("policy")
                wrap(policyTitle[p] ?: "", pfs, false, wi - 16).take(4).forEachIndexed { k, line ->
                    svg.text(x + wi / 2, by0 + 92 + k * 24, line, pfs, false, MUTED, "middle")
                }
                pos[it.second] = x to wi
            }
            x += wi + gap * scale
        }
        // A brace per quality gate under the steps (from spec.gate of the step).
        val groups = mutableListOf<Pair<String?, MutableList<String>>>()
        order.forEach { n ->
            val g = stepsByName.getValue(n).text("gate")
            if (groups.isNotEmpty() && groups.last().first == g) groups.last().second += n else groups += g to mutableListOf(n)
        }
        val yb = by0 + 104 + lines * 24
        groups.forEach { (g, ns) ->
            if (g == null || g !in gateTitle) return@forEach
            val x1 = pos.getValue(ns.first()).first
            val x2 = pos.getValue(ns.last()).let { it.first + it.second }
            svg.add("<path d=\"M${f(x1 + 4)},${f(yb)} v10 H${f(x2 - 4)} v-10\" fill=\"none\" stroke=\"$MUTED\" stroke-width=\"2.5\"/>")
            val lw = tw(gateTitle.getValue(g), 21, true) + 34
            svg.diamond((x1 + x2) / 2 - lw / 2 + 10, yb + 36, 10)
            svg.text((x1 + x2) / 2 - lw / 2 + 28, yb + 44, gateTitle.getValue(g), 21, true)
        }
        if (backlog.isNotEmpty()) {
            var bx = ax + 36
            val y = top + sh - 90
            svg.text(bx, y + 30, "BACKLOG", 18, true, C_GAP, ls = 2)
            bx += tw("BACKLOG", 18, true) + 40
            backlog.forEach { st ->
                val s = st.label + (st.text("gate")?.let { g -> gateTitle[g]?.let { "  ·  $it" } } ?: "")
                val wi = tw(s, 22) + 32
                svg.rect(bx, y, wi, 46.0, "#FFFFFF", 12, C_GAP, 2.5, "8 6")
                svg.text(bx + wi / 2, y + 31, s, 22, false, C_GAP, "middle")
                bx += wi + 18
            }
        }
        return top + sh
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
        // Badges: norm and explain, so an explain on a norm stands out.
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
        if (p.nonNegotiable || p.manual || (owned && p.compliance == Compliance.EXPLAIN.wire)) yy += 40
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
        p.steps.forEach { n ->
            val st: Doc = stepsByName.getValue(n)
            val s = if (n in num) "Stap ${num[n]}. ${st.label}" else "Stap in de backlog: ${st.label}"
            if (draw) svg.text(x + pad, yy + 22, s, 20, true, if (n in num) MUTED else C_GAP)
            yy += 32
        }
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

    private fun policies(top: Double): Double {
        val bg = svg.mark()
        val label = "Policies (${applicable.size})"
        svg.text(ax + 36, top + 62, label, 36, true)
        val sub =
            "per gate, in de volgorde van de pipeline  ·  P: het principle (het waarom)  ·  " +
                "gekleurd: de perspectieven  ·  NORM: de policy is een norm" +
                if (owned) "  ·  met de explains" else ""
        svg.text(ax + 36 + tw(label, 36, true) + 24, top + 60, sub, 24, false, MUTED)
        // The gates and their policies in the order of FCD-studio (F9): set by the owner, or derived from the steps.
        val cols =
            Order
                .gates(fcd)
                .map { g ->
                    val rank = Order.policies(fcd, g).withIndex().associate { (i, n) -> n to i }
                    g to applicable.filter { it.gate == g.name }.sortedBy { rank[it.name] ?: Int.MAX_VALUE }
                }.filter { it.second.isNotEmpty() } + withoutGate()
        val nc = cols.size.coerceAtLeast(1)
        val cg = 28.0
        val cw = (aw - 72 - cg * (nc - 1)) / nc
        val ctop = top + 120
        var maxy = ctop
        cols.forEachIndexed { i, (g, ps) ->
            val x = ax + 36 + i * (cw + cg)
            var y = ctop
            val hdr = svg.mark()
            svg.diamond(x + 26, y + 40)
            svg.text(x + 50, y + 49, g.label, 30, true)
            svg.text(x + cw - 20, y + 48, "${ps.size}", 30, true, MUTED, "end")
            g.text("approver")?.let { svg.text(x + 20, y + 84, "goedkeurder (van vóór F10): $it", 20, false, MUTED) }
            y += 104
            ps.forEach { p -> y += card(p, x + 12, y, cw - 24, true) + 18 }
            svg.set(hdr, rectString(x, ctop, cw, y - ctop, BG, 18))
            maxy = maxOf(maxy, y)
        }
        val h = maxy - top + 36
        svg.set(bg, rectString(ax, top, aw, h, "#FFFFFF", 24))
        return top + h
    }

    /** Only in a preview: the policies without a (known) gate, a finding, in a column of their own. */
    private fun withoutGate(): List<Pair<Doc, List<PolicyView>>> {
        if (findings == null) return emptyList()
        val known = gates.map { it.name }.toSet()
        val ps = applicable.filter { it.gate == null || it.gate !in known }.sortedBy { stepIndex(it) }
        return if (ps.isEmpty()) emptyList() else listOf(newDoc(Kind.QualityGate, "zonder-gate", "Zonder gate (bevinding)") to ps)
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
        /** Folds the policies that are not applicable in and out, when the plate is opened as SVG (not as an image). */
        const val SCRIPT =
            "<script><![CDATA[(function(){var s=document.documentElement,g=document.getElementById('nvt')," +
                "t=document.getElementById('nvt-toggle');if(!g||!t)return;t.addEventListener('click',function(){" +
                "var open=g.style.display==='none';g.style.display=open?'':'none';" +
                "var h=open?s.getAttribute('data-h-open'):s.getAttribute('data-h-closed');" +
                "s.setAttribute('height',h);s.setAttribute('viewBox','0 0 3840 '+h);});})();]]></script>"
    }
}
