// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

/**
 * Copied from stellartimelock/FILES main, commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES.
 */

/** One line of a Word document as the viewer shows it. */
data class OfficeLine(
    val text: String,
    val heading: Int = 0,
    val list: ListKind = ListKind.NONE,
    val number: Int = 0,
) {
    fun display(): String = when (list) {
        ListKind.BULLET -> if (text.isEmpty()) "•" else "• $text"
        ListKind.NUMBER -> if (text.isEmpty()) "$number." else "$number. $text"
        ListKind.NONE -> text
    }
}

data class OfficeView(val lines: List<OfficeLine>, val truncated: Boolean)

/**
 * Turns word-processing paragraphs into viewer lines: a blank line between
 * paragraphs, list items stacked, and a line break kept inside its paragraph.
 */
object WordView {
    fun layout(paragraphs: List<WordParagraph>, limit: Int): OfficeView {
        val out = ArrayList<OfficeLine>()
        var count = 0
        var truncated = false
        var number = 0
        var previous = ListKind.NONE
        var started = false
        fun add(line: OfficeLine): Boolean {
            if (truncated) return false
            val shown = line.display()
            val next = if (out.isEmpty()) shown.length else count + 1 + shown.length
            if (out.isNotEmpty() && next > limit) {
                truncated = true
                return false
            }
            if (out.isEmpty() && shown.length > limit) {
                out += OfficeLine(shown.take(limit))
                truncated = true
                return false
            }
            out += line
            count = next
            return true
        }
        for (paragraph in paragraphs) {
            if (truncated) break
            val continuing = started && paragraph.list != ListKind.NONE && paragraph.list == previous
            if (started && !continuing && !add(OfficeLine(""))) break
            if (paragraph.list == ListKind.NUMBER) number += 1 else if (paragraph.list == ListKind.NONE) number = 0
            val parts = paragraph.plain().split('\n')
            for ((index, part) in parts.withIndex()) {
                val first = index == 0
                val line = OfficeLine(
                    text = part,
                    heading = if (first) paragraph.heading else 0,
                    list = if (first) paragraph.list else ListKind.NONE,
                    number = if (first && paragraph.list == ListKind.NUMBER) number else 0,
                )
                if (!add(line)) break
            }
            previous = paragraph.list
            started = true
        }
        return OfficeView(out, truncated)
    }

    fun render(lines: List<OfficeLine>): String =
        lines.joinToString("\n") { it.display() }.trim()
}

/** The open viewer has to be read again after a save of that same file. */
object PreviewReload {
    fun shouldReload(openUri: String?, savedUri: String): Boolean =
        !openUri.isNullOrEmpty() && openUri == savedUri
}
