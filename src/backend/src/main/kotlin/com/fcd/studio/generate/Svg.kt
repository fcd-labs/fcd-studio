package com.fcd.studio.generate

/**
 * A small SVG writer for the plates, after the generator of the basisplaat (fcd/generators/fcd_basisplaat.py).
 * Text width is estimated per character (Inter-like proportions), so no font is needed in the image.
 */
class Svg {
    private val out = mutableListOf<String>()

    val size: Int get() = out.size

    /** The icon of FCD (src/frontend/public/fcd-icoon.svg): the circle in four blues, the product in the middle. */
    fun icon(
        x: Double,
        y: Double,
        size: Double,
    ) {
        add(
            "<g class=\"fcd-icoon\" transform=\"translate(${f(x)} ${f(y)}) scale(${f(size / 100)})\">" +
                "<rect width=\"100\" height=\"100\" rx=\"22\" fill=\"#FFF1B3\"/>" +
                "<g fill=\"none\" stroke-width=\"12\" stroke-dasharray=\"47.5 178.7\">" +
                listOf("#A9CBEE" to -82.5, "#6AA0DA" to 7.5, "#3A72B8" to 97.5, "#1E4A86" to 187.5).joinToString("") { (c, r) ->
                    "<circle cx=\"50\" cy=\"50\" r=\"36\" stroke=\"$c\" transform=\"rotate($r 50 50)\"/>"
                } +
                "</g>" +
                "<ellipse cx=\"44.5\" cy=\"37\" rx=\"5\" ry=\"3.2\" fill=\"#DC2626\" transform=\"rotate(-15 44.5 37)\"/>" +
                "<ellipse cx=\"55.5\" cy=\"37\" rx=\"5\" ry=\"3.2\" fill=\"#DC2626\" transform=\"rotate(15 55.5 37)\"/>" +
                "<rect x=\"38\" y=\"47\" width=\"24\" height=\"18\" rx=\"1.5\" fill=\"#16A34A\"/>" +
                "<rect x=\"35\" y=\"40\" width=\"30\" height=\"8\" rx=\"1.5\" fill=\"#15803D\"/>" +
                "<rect x=\"47.5\" y=\"40\" width=\"5\" height=\"25\" fill=\"#DC2626\"/></g>",
        )
    }

    fun add(s: String) {
        out += s
    }

    fun set(
        index: Int,
        s: String,
    ) {
        out[index] = s
    }

    fun insert(
        index: Int,
        s: String,
    ) {
        out.add(index, s)
    }

    /** A placeholder whose content is set later (a background whose height is known afterwards). */
    fun mark(): Int {
        out += ""
        return out.size - 1
    }

    fun text(
        x: Double,
        y: Double,
        s: String,
        size: Int,
        bold: Boolean = false,
        fill: String = INK,
        anchor: String = "start",
        ls: Int = 0,
    ) = add(
        "<text x=\"${f(x)}\" y=\"${f(y)}\" font-family=\"$FONT\" font-size=\"$size\" font-weight=\"${if (bold) 700 else 400}\" " +
            "fill=\"$fill\" text-anchor=\"$anchor\" letter-spacing=\"$ls\">${esc(s)}</text>",
    )

    fun rect(
        x: Double,
        y: Double,
        w: Double,
        h: Double,
        fill: String,
        rx: Int = 0,
        stroke: String? = null,
        sw: Double = 0.0,
        dash: String? = null,
    ) = add(rectString(x, y, w, h, fill, rx, stroke, sw, dash))

    fun diamond(
        x: Double,
        y: Double,
        r: Int = 13,
        fill: String = INK,
    ) = add("<path d=\"M${f(x)},${f(y - r)} l$r,$r l-$r,$r l-$r,-$r z\" fill=\"$fill\"/>")

    /** A rounded label; returns its width. */
    fun chip(
        x: Double,
        y: Double,
        s: String,
        color: String,
        size: Int = 20,
        dashed: Boolean = false,
        solid: Boolean = false,
    ): Double {
        val w = tw(s, size, true) + 28
        val h = size + 16.0
        val fc: String
        when {
            dashed -> {
                rect(x, y, w, h, "#FFFFFF", rx = (h / 2).toInt(), stroke = C_GAP, sw = 2.5, dash = "8 6")
                fc = C_GAP
            }

            solid -> {
                rect(x, y, w, h, color, rx = (h / 2).toInt())
                fc = "#FFFFFF"
            }

            else -> {
                rect(x, y, w, h, color + "1A", rx = (h / 2).toInt(), stroke = color, sw = 2.0)
                fc = color
            }
        }
        text(x + w / 2, y + h / 2 + size * 0.36, s, size, true, fc, "middle")
        return w
    }

    fun render(
        width: Int,
        height: Int,
        extra: String = "",
    ): String =
        (
            listOf(
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$width\" height=\"$height\" viewBox=\"0 0 $width $height\"$extra>",
                "<rect x=\"0\" y=\"0\" width=\"100%\" height=\"100%\" fill=\"$BG\"/>",
            ) + out.filter { it.isNotEmpty() } + "</svg>"
        ).joinToString("\n") + "\n"

    companion object {
        const val FONT = "Inter, Segoe UI, sans-serif"
        const val INK = "#1F2937"
        const val MUTED = "#5B6472"
        const val RULE = "#DDE2E9"
        const val BG = "#F2F4F7"
        const val C_GAP = "#8A3FC2"
        const val C_NORM = "#B42318"
        const val C_EXPLAIN = "#C56A00"
        const val C_OK = "#239B45"
        const val C_MANUAL = "#1D5FA8"
        const val C_STEP = "#1E4A86"

        /** One color per perspective, in the order of the file (as in the basisplaat). */
        val PCOLORS =
            listOf("#7B3FB2", "#4C6FFF", "#C56A00", "#2176C7", "#239B45", "#1AA6B7", "#8A6D1F", "#C0392B", "#3D5A80", "#D0458C")

        fun f(d: Double): String = String.format(java.util.Locale.ROOT, "%.1f", d)

        fun esc(s: String): String =
            s
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")

        fun rectString(
            x: Double,
            y: Double,
            w: Double,
            h: Double,
            fill: String,
            rx: Int = 0,
            stroke: String? = null,
            sw: Double = 0.0,
            dash: String? = null,
        ): String {
            var st = if (stroke != null) " stroke=\"$stroke\" stroke-width=\"${f(sw)}\"" else ""
            if (dash != null) st += " stroke-dasharray=\"$dash\""
            return "<rect x=\"${f(x)}\" y=\"${f(y)}\" width=\"${f(w)}\" height=\"${f(h)}\" rx=\"$rx\" fill=\"$fill\"$st/>"
        }

        /** Estimated width of a text, in pixels. */
        fun tw(
            s: String,
            size: Int,
            bold: Boolean = false,
        ): Double {
            var em = 0.0
            for (c in s) {
                em +=
                    when {
                        c == ' ' -> 0.28
                        c in "iljI.,:;'|!·()[]" -> 0.28
                        c in "frt-" -> 0.38
                        c in "mwMW" -> 0.86
                        c.isUpperCase() -> 0.68
                        c.isDigit() -> 0.6
                        else -> 0.56
                    }
            }
            return em * size * (if (bold) 1.06 else 1.0)
        }

        fun wrap(
            s: String,
            size: Int,
            bold: Boolean,
            maxw: Double,
        ): List<String> {
            val lines = mutableListOf<String>()
            var cur = ""
            for (w in s.split(" ").flatMap { breakWord(it, size, bold, maxw) }) {
                val t = "$cur $w".trim()
                if (cur.isNotEmpty() && tw(t, size, bold) > maxw) {
                    lines += cur
                    cur = w
                } else {
                    cur = t
                }
            }
            return lines + cur
        }

        /** A word that is wider than the line, in parts; so no text runs out of its box. */
        private fun breakWord(
            word: String,
            size: Int,
            bold: Boolean,
            maxw: Double,
        ): List<String> {
            val parts = mutableListOf<String>()
            var cur = ""
            for (c in word) {
                if (cur.isNotEmpty() && tw(cur + c, size, bold) > maxw) {
                    parts += cur
                    cur = ""
                }
                cur += c
            }
            return parts + cur
        }
    }
}
