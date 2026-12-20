package dev.scriptor

object AsciiText {

    fun format(
        text: String,
        width: Int,
        headline: String? = null,
        padding: Int = 1,
        corner: String = "+",
        vertical: String = "|",
        horizontal: String = "-",
    ): String {
        require(width > padding * 2)

        val contentWidth = width - padding * 2
        val lines = text.split("\n").flatMap {
            wrap(it, contentWidth)
        }

        val border = if (headline == null) {
            corner + horizontal.repeat(width) + corner
        } else {
            require(headline.length + 2 <= width) {
                "Headline is too long for the specified width."
            }

            val remaining = width - headline.length - 2
            val left = remaining / 2
            val right = remaining - left

            corner + horizontal.repeat(left) + " $headline " + horizontal.repeat(right) + corner
        }

        return buildList {
            add(border)

            lines.forEach { line ->
                add(vertical + " ".repeat(padding) + line.padEnd(contentWidth) + " ".repeat(padding) + vertical)
            }

            add(corner + horizontal.repeat(width) + corner)
        }.joinToString("\n")
    }

    private fun wrap(text: String, width: Int): List<String> {
        if (text.isEmpty()) return listOf("")

        val result = mutableListOf<String>()
        var line = ""

        for (word in text.trim().split(Regex("\\s+"))) {
            if (word.length > width) {
                if (line.isNotEmpty()) {
                    result.add(line)
                    line = ""
                }

                word.chunked(width).dropLast(1).forEach(result::add)
                line = word.takeLast(word.length % width)
                    .ifEmpty { word.takeLast(width) }

                continue
            }

            val candidate = if (line.isEmpty()) word else "$line $word"

            if (candidate.length > width) {
                result.add(line)
                line = word
            } else {
                line = candidate
            }
        }

        if (line.isNotEmpty()) result.add(line)

        return result
    }
}
