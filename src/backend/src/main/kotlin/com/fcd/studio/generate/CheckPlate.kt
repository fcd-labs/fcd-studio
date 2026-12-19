package com.fcd.studio.generate

import com.fcd.studio.check.Rules
import com.fcd.studio.diff.FcdDiff
import com.fcd.studio.generate.Svg.Companion.BG
import com.fcd.studio.generate.Svg.Companion.C_EXPLAIN
import com.fcd.studio.generate.Svg.Companion.C_NORM
import com.fcd.studio.generate.Svg.Companion.C_OK
import com.fcd.studio.generate.Svg.Companion.INK
import com.fcd.studio.generate.Svg.Companion.MUTED
import com.fcd.studio.generate.Svg.Companion.RULE
import com.fcd.studio.generate.Svg.Companion.rectString
import com.fcd.studio.generate.Svg.Companion.tw
import com.fcd.studio.generate.Svg.Companion.wrap
import com.fcd.studio.model.Compliance
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.PolicyView
import java.time.LocalDate

/**
 * The Checkplaat FCD-‹naam›: is it right and complete? The rules of the check (S2), comply or explain in numbers,
 * the explains with decided by and end date, and the difference with FCD-basis.
 * FCD-studio only records and shows: after an end date it is a conversation between people.
 */
class CheckPlate(
    private val fcd: Fcd,
    private val heading: String,
    private val source: String,
    private val basisDiff: FcdDiff?,
    private val today: LocalDate,
) {
    private val w = 3840
    private val ax = 60.0
    private val aw = w - 120.0
    private val svg = Svg()
    private val views = PolicyView.all(fcd)

    fun render(): String {
        svg.icon(ax, 52.0, 120.0)
        svg.text(ax + 148, 112.0, heading, 68, true)
        svg.text(ax + 150, 162.0, source, 28, false, MUTED)
        var y = 220.0
        val colW = (aw - 40) / 2
        val left = rules(ax, y, colW)
        val right = numbers(ax + colW + 40, y, colW)
        y = maxOf(left, right) + 40
        y = explains(y)
        y = difference(y + 40)
        return svg.render(w, (y + 50).toInt())
    }

    private fun rules(
        x: Double,
        top: Double,
        cw: Double,
    ): Double {
        val bg = svg.mark()
        svg.text(x + 36, top + 62, "Juist en volledig", 36, true)
        svg.text(
            x + 36 + tw("Juist en volledig", 36, true) + 24,
            top + 60,
            "de controle van FCD-studio, zonder bevindingen",
            24,
            false,
            MUTED,
        )
        var y = top + 110
        Rules.DESCRIPTIONS.values.forEach { d ->
            svg.add(
                "<circle cx=\"${Svg.f(x + 52)}\" cy=\"${Svg.f(y + 14)}\" r=\"14\" fill=\"$C_OK\"/>" +
                    "<path d=\"M${Svg.f(x + 45)},${Svg.f(y + 14)} l5,5 l10,-11\" fill=\"none\" stroke=\"#FFFFFF\" stroke-width=\"3\"/>",
            )
            svg.text(x + 80, y + 22, d, 24)
            y += 46
        }
        val h = y - top + 20
        svg.set(bg, rectString(x, top, cw, h, "#FFFFFF", 24))
        return top + h
    }

    private fun numbers(
        x: Double,
        top: Double,
        cw: Double,
    ): Double {
        val bg = svg.mark()
        svg.text(x + 36, top + 62, "Comply or explain", 36, true)
        val explain = views.count { it.compliance == Compliance.EXPLAIN.wire }
        val na = views.count { it.compliance == Compliance.NOT_APPLICABLE.wire }
        val items =
            listOf(
                views.size to "policies",
                views.size - explain - na to "comply",
                explain to "explain",
                na to "niet van toepassing",
                views.count { it.nonNegotiable } to "normen",
                views.count { it.nonNegotiable && it.compliance != Compliance.COMPLY.wire } to "explains op een norm",
            )
        var y = top + 130
        items.chunked(3).forEach { row ->
            var xx = x + 36
            row.forEach { (n, s) ->
                val color = if (s == "explains op een norm" && n > 0) C_NORM else INK
                svg.text(xx, y + 40, n.toString(), 64, true, color)
                svg.text(xx, y + 80, s, 24, false, MUTED)
                xx += (cw - 72) / 3
            }
            y += 130
        }
        val expired =
            views.count { v ->
                v.explanation?.until?.let { runCatching { LocalDate.parse(it) < today }.getOrDefault(false) } ==
                    true
            }
        if (expired > 0) {
            svg.text(x + 36, y + 20, "$expired explain(s) voorbij de einddatum: een gesprek tussen mensen", 24, true, C_NORM)
            y += 40
        }
        val h = maxOf(y - top + 20, 180.0)
        svg.set(bg, rectString(x, top, cw, h, "#FFFFFF", 24))
        return top + h
    }

    private fun explains(top: Double): Double {
        val bg = svg.mark()
        val list = views.filter { it.compliance != Compliance.COMPLY.wire }
        svg.text(ax + 36, top + 62, "Explains (${list.size})", 36, true)
        val cols = listOf("Policy" to 0.30, "Soort" to 0.12, "Reden" to 0.34, "Besloten door" to 0.12, "Einddatum" to 0.12)
        val tw0 = aw - 72
        var x = ax + 36
        cols.forEach { (c, frac) ->
            svg.text(x, top + 112, c.uppercase(), 18, true, MUTED, ls = 2)
            x += tw0 * frac
        }
        var y = top + 130
        if (list.isEmpty()) {
            svg.text(ax + 36, y + 30, "Geen explains: alle policies zijn comply.", 24, false, MUTED)
            y += 50
        }
        list.forEach { p ->
            val e = p.explanation
            val soort = if (p.compliance == Compliance.EXPLAIN.wire) "explain" else "niet van toepassing"
            val cells =
                listOf(
                    (if (p.nonNegotiable) "NORM · " else "") + (if (p.manual) "HANDMATIG · " else "") + (p.title ?: p.name),
                    soort,
                    e?.reason ?: "",
                    e?.decidedBy ?: "",
                    e?.until ?: "",
                )
            val wrapped = cells.mapIndexed { i, c -> wrap(c, 22, i == 0, tw0 * cols[i].second - 24) }
            val lines = wrapped.maxOf { it.size }
            val rowH = lines * 30 + 18.0
            svg.add(rectString(ax + 24, y, aw - 48, rowH, if (p.nonNegotiable) C_NORM + "10" else BG, 10))
            var xx = ax + 36
            wrapped.forEachIndexed { i, ls ->
                val expired = i == 4 && cells[4].isNotEmpty() && runCatching { LocalDate.parse(cells[4]) < today }.getOrDefault(false)
                val color =
                    when {
                        expired -> C_NORM
                        i == 1 && soort == "explain" -> C_EXPLAIN
                        else -> INK
                    }
                ls.forEachIndexed { k, l -> svg.text(xx, y + 32 + k * 30, l, 22, i == 0 || expired, color) }
                xx += tw0 * cols[i].second
            }
            y += rowH + 8
        }
        val h = y - top + 20
        svg.set(bg, rectString(ax, top, aw, h, "#FFFFFF", 24))
        return top + h
    }

    private fun difference(top: Double): Double {
        val bg = svg.mark()
        svg.text(ax + 36, top + 62, "Verschil met FCD-basis", 36, true)
        var y = top + 100
        if (basisDiff == null) {
            svg.text(ax + 36, y + 30, "Geen FCD-basis om mee te vergelijken.", 24, false, MUTED)
            y += 50
        } else {
            val own = basisDiff.policies.filter { it.change == FcdDiff.ADDED }
            val changed = basisDiff.policies.filter { it.change == FcdDiff.CHANGED }
            val removed = basisDiff.policies.filter { it.change == FcdDiff.REMOVED }
            val groups =
                listOf(
                    "Eigen policies" to own,
                    "Gewijzigde policies" to changed,
                    "Niet uit FCD-basis overgenomen" to removed,
                )
            groups.forEach { (label, ps) ->
                svg.text(ax + 36, y + 30, "$label (${ps.size})", 26, true)
                y += 44
                ps.forEach { c ->
                    val detail = if (c.change == FcdDiff.CHANGED) "  ·  " + c.properties.joinToString(", ") { it.property } else ""
                    svg.text(ax + 60, y + 24, (c.title ?: c.policy) + detail, 22, false, INK)
                    y += 34
                }
                y += 12
            }
        }
        val h = y - top + 20
        svg.set(bg, rectString(ax, top, aw, h, "#FFFFFF", 24, RULE, 0.0))
        return top + h
    }
}
