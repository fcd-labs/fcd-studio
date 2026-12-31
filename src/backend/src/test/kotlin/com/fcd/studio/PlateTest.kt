package com.fcd.studio

import com.fcd.studio.edit.Edits
import com.fcd.studio.edit.NewGate
import com.fcd.studio.edit.NewStep
import com.fcd.studio.edit.PolicyEdit
import com.fcd.studio.generate.OverviewPlate
import com.fcd.studio.generate.Svg
import com.fcd.studio.model.Fcd
import com.fcd.studio.model.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The pipeline and the policies on the Overzichtsplaat, also with many gates and policies and with long names. */
class PlateTest {
    private data class Text(
        val x: Double,
        val y: Double,
        val size: Int,
        val bold: Boolean,
        val anchor: String,
        val s: String,
    ) {
        private val w = Svg.tw(s, size, bold)
        val left = if (anchor == "end") x - w else if (anchor == "middle") x - w / 2 else x
        val right = left + w
    }

    private val pattern =
        Regex(
            "<text x=\"([\\d.-]+)\" y=\"([\\d.-]+)\" .*?font-size=\"(\\d+)\" font-weight=\"(\\d+)\" " +
                ".*?text-anchor=\"(\\w+)\".*?>(.*?)</text>",
        )

    private fun texts(svg: String) =
        pattern
            .findAll(svg)
            .map { it.groupValues }
            .map { Text(it[1].toDouble(), it[2].toDouble(), it[3].toInt(), it[4] == "700", it[5], it[6]) }
            .toList()

    private fun plate(fcd: Fcd): String = OverviewPlate(fcd, "FCD-basis", "test", false).render()

    /** The fixture with extra gates; each new gate has [policies] policies, each with its own step. */
    private fun withGates(
        gates: Int,
        policies: (Int) -> Int = { 2 },
        long: Boolean = false,
    ): Fcd {
        var fcd = TestKit.fixtureBasis()
        val stepTitle = if (long) "Stap${"heellangwoord".repeat(6)} en nog een heel lange naam erachter" else "Stapnaam"
        val gateTitle = if (long) "Gate met een heel lange naam die niet op één regel past" else "Gatenaam"
        val extra = gates - fcd.of(Kind.QualityGate).size
        (1..extra).forEach { g ->
            (1..policies(g)).forEach { p ->
                fcd =
                    Edits.putPolicy(
                        fcd,
                        "policy-$g-$p",
                        PolicyEdit(
                            title = "Uitspraak $p van gate $g is waar",
                            principles = listOf("secure-by-default"),
                            perspectives = listOf("security"),
                            newStep =
                                NewStep(
                                    "step-$g-$p",
                                    "$stepTitle $g-$p",
                                    "container",
                                ),
                            gate = if (p == 1) null else "gate-$g",
                            newGate =
                                if (p == 1) {
                                    NewGate("gate-$g", "$gateTitle $g")
                                } else {
                                    null
                                },
                        ),
                        create = true,
                        owned = false,
                    )
            }
        }
        assertEquals(gates, fcd.of(Kind.QualityGate).size)
        return fcd
    }

    private fun assertReadable(svg: String) {
        val all = texts(svg)
        assertTrue(all.size > 20)
        all.forEach { assertTrue(it.left >= 60 && it.right <= OverviewPlate.WIDTH - 60, "outside the plate: $it") }
        all.groupBy { it.y }.values.forEach { line ->
            line.sortedBy { it.left }.zipWithNext { a, b -> assertTrue(a.right <= b.left, "'${a.s}' runs into '${b.s}'") }
        }
    }

    /** The title of a gate in the pipeline: it ends at its stop. */
    private fun stops(svg: String) = texts(svg).filter { it.size == 30 && it.anchor == "end" && !it.s.all(Char::isDigit) }

    private fun balls(svg: String) = Regex("<circle class=\"step\".*?/>").findAll(svg).map { it.value }.toList()

    @Test
    fun `every gate has an arrow to its policies, and every row of gates has its policies right below it`() {
        val svg = plate(withGates(8))
        assertEquals(8, Regex("class=\"gate-link\"").findAll(svg).count())
        val first = stops(svg).minOf { it.y }
        val second = stops(svg).maxOf { it.y }
        val headers = texts(svg).filter { "controleert" in it.s }.map { it.y }
        assertEquals(4, headers.count { it > first && it < second })
        assertEquals(4, headers.count { it > second })
    }

    @Test
    fun `the balls of many steps before one gate do not touch each other`() {
        val svg = plate(withGates(6, { if (it == 1) 20 else 1 }))
        val circle = Regex("cx=\"([\\d.]+)\" cy=\"([\\d.]+)\" r=\"([\\d.]+)\"")
        val all = balls(svg).map { b -> circle.find(b)!!.groupValues.drop(1).map { it.toDouble() } }
        all.groupBy { it[1] }.values.forEach { line ->
            line.sortedBy { it[0] }.zipWithNext { a, b -> assertTrue(a[0] + a[2] < b[0] - b[2], "$a touches $b") }
        }
    }

    @Test
    fun `many gates are at most seven next to each other and nothing overlaps`() {
        listOf(listOf(2), listOf(5), listOf(7), listOf(4, 4), listOf(6, 6), listOf(5, 5, 5)).forEach { rows ->
            val n = rows.sum()
            val svg = plate(withGates(n))
            assertReadable(svg)
            assertEquals(rows, stops(svg).groupBy { it.y }.toSortedMap().values.map { it.size }, "$n gates")
        }
    }

    @Test
    fun `twenty policies in one gate, and long names of steps and gates, stay in their column`() {
        val twenty = plate(withGates(5, { if (it == 1) 20 else 1 }))
        assertReadable(twenty)
        assertTrue(texts(twenty).any { it.s == "Stapnaam 1-20" })
        assertReadable(plate(withGates(8, long = true)))
    }

    @Test
    fun `production is the last column, without a stop and without an arrow`() {
        val before = withGates(5)
        val name = "policy-1-2"
        val step = "step-1-2"
        val edit = TestKit.editOf(com.fcd.studio.model.PolicyView.of(before, before.find(Kind.Policy, name)!!))
        val fcd = Edits.putPolicy(before, name, edit.copy(gate = null, production = true), create = false, owned = false)
        val svg = plate(com.fcd.studio.model.Order.deriveSteps(fcd))
        assertReadable(svg)
        assertEquals("Productie", stops(svg).maxBy { it.right }.s)
        assertEquals(5, Regex("class=\"gate-link\"").findAll(svg).count())
        val all = texts(svg).map { it.s }
        assertEquals(1, all.count { it == "In productie geldt 1 policy" })
        assertEquals(1, all.count { it.startsWith("Stap: ${fcd.find(Kind.Step, step)!!.label}") })
        assertFalse(all.any { "bevinding" in it })
        // The circle: from production back to the start, once, and also with a second row.
        assertEquals(1, all.count { it == "leren  →  nieuwe intent" })
        val path = Regex("class=\"circle\" d=\"M([\\d.]+),([\\d.]+) V([\\d.]+) H([\\d.]+) V([\\d.]+)").find(svg)!!.groupValues.drop(1)
        val (x, from, under, left, start) = path.map { it.toDouble() }
        assertTrue(left < x && start < from && from < under)
        assertTrue(texts(svg).filter { "Uitspraak" in it.s }.all { it.y < under })
        // Without production the plate does not mention it, and there is no circle.
        assertFalse(plate(before).contains("Productie"))
        assertFalse(plate(before).contains("class=\"circle\""))
    }

    @Test
    fun `every step is once in the pipeline and once at the top of its policy, the backlog only at its policy`() {
        var fcd = withGates(5)
        fcd = Edits.putStep(fcd, "step-1-2", "Later", "container", backlog = true, create = false)
        val svg = plate(fcd)
        val all = texts(svg).map { it.s }
        fcd.pipeline!!.list("steps").forEachIndexed { i, n ->
            val label = fcd.find(Kind.Step, n)!!.label
            assertEquals(1, all.count { it == label }, label)
            assertEquals(1, all.count { it.startsWith("Stap: $label") }, label)
            // The number: on the line, at the name and on the policy (above that are the counts of the plate).
            assertEquals(3, texts(svg).count { it.y > 300 && it.s == "${i + 1}" }, label)
        }
        assertEquals(0, all.count { it == "Later" })
        assertEquals(1, all.count { it.startsWith("Stap in de backlog: Later") })
        assertTrue(all.any { it == "Stap: Stapnaam 1-1 · per container" }, all.filter { it.startsWith("Stap ") }.toString())
        // The ball of a step in the backlog is dashed and has no number.
        assertEquals(1, balls(svg).count { "stroke-dasharray" in it })
        // The statement is only on the card of the policy.
        assertEquals(1, all.count { it == "Uitspraak 1 van gate 1 is waar" })
        assertFalse(all.contains("BACKLOG"))
    }
}
