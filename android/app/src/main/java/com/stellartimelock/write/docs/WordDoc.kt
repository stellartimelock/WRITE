// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

/**
 * Copied from stellartimelock/FILES main, commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES.
 */

/** A word-processing file reduced to the formatting Write edits, plus the bits it must put back. */
enum class ListKind { NONE, BULLET, NUMBER }

data class WordRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    /** Run properties other than bold, italic, and underline, kept verbatim. */
    val extraRpr: String = "",
    val beforeXml: String = "",
    val afterXml: String = "",
    val styleName: String? = null,
    /** What the named style already applies, so a save doesn't stack it twice. */
    val styleBold: Boolean = false,
    val styleItalic: Boolean = false,
    val styleUnderline: Boolean = false,
    /** RTF controls for this run (font, size, color) other than bold, italic, and underline. */
    val rtfPrefix: String = "",
)

data class WordParagraph(
    val runs: List<WordRun> = listOf(WordRun("")),
    val heading: Int = 0,
    val list: ListKind = ListKind.NONE,
    val numId: String? = null,
    val ilvl: String = "0",
    /** Paragraph properties other than heading style and list numbering. */
    val extraPpr: String = "",
    val styleName: String? = null,
    val listStyleName: String? = null,
    /** RTF paragraph controls other than the ones [heading] and [list] already cover. */
    val rtfPara: String = "",
    val rtfList: String = "",
) {
    fun plain(): String = buildString { runs.forEach { append(it.text) } }

    fun withText(text: String): WordParagraph {
        val old = plain()
        if (text == old) return this
        var prefix = 0
        val max = minOf(old.length, text.length)
        while (prefix < max && old[prefix] == text[prefix]) prefix++
        var suffix = 0
        while (suffix < old.length - prefix && suffix < text.length - prefix &&
            old[old.length - 1 - suffix] == text[text.length - 1 - suffix]
        ) suffix++
        return replaceRange(prefix, old.length - suffix, text.substring(prefix, text.length - suffix))
    }

    /** [start] and [end] are indexes in [plain]. An empty range toggles the whole paragraph. */
    fun toggle(start: Int, end: Int, mark: Mark): WordParagraph {
        val chars = expand()
        if (chars.isEmpty()) {
            val run = runs.firstOrNull() ?: WordRun("")
            val on = mark.of(run)
            return copy(runs = listOf(mark.set(run, !on)))
        }
        val from = minOf(start, end).coerceIn(0, chars.size)
        val to = maxOf(start, end).coerceIn(0, chars.size)
        val range = if (from == to) 0 until chars.size else from until to
        val turnOn = range.any { !mark.of(chars[it].second) }
        val updated = chars.mapIndexed { index, pair ->
            if (index in range) pair.first to mark.set(pair.second, turnOn) else pair
        }
        return copy(runs = regroup(updated))
    }

    fun applyEdit(newText: String): List<WordParagraph> {
        var para = this
        var text = newText
        val out = mutableListOf<WordParagraph>()
        while (true) {
            val nl = text.indexOf('\n')
            if (nl < 0) {
                out += para.withText(text)
                break
            }
            val without = text.removeRange(nl, nl + 1)
            val updated = para.withText(without)
            out += updated.replaceRange(nl, without.length, "")
            para = updated.replaceRange(0, nl, "").copy(heading = 0)
            text = without.substring(nl)
        }
        return out
    }

    private fun replaceRange(start: Int, endExclusive: Int, insert: String): WordParagraph {
        val out = mutableListOf<WordRun>()
        var pos = 0
        var inserted = false
        for (run in runs) {
            val a = pos
            val b = pos + run.text.length
            pos = b
            when {
                b < start || (b == start && start != endExclusive) -> out += run
                a >= endExclusive && !(a == endExclusive && !inserted) -> out += run
                a >= endExclusive && !inserted -> {
                    insertAt(out, insert)
                    inserted = true
                    out += run
                }
                else -> {
                    val left = (start - a).coerceIn(0, run.text.length)
                    val right = (b - endExclusive).coerceIn(0, run.text.length)
                    val rightText = run.text.takeLast(right)
                    if (!inserted) {
                        out += run.copy(text = run.text.take(left) + insert + rightText)
                        inserted = true
                    } else if (rightText.isNotEmpty()) {
                        out += run.copy(text = rightText, beforeXml = "")
                    } else if (run.beforeXml.isNotEmpty() || run.afterXml.isNotEmpty()) {
                        stickMarks(out, run.beforeXml + run.afterXml)
                    }
                }
            }
        }
        if (!inserted) insertAt(out, insert)
        return copy(runs = out.ifEmpty { listOf(WordRun(insert)) })
    }

    private fun insertAt(out: MutableList<WordRun>, insert: String) {
        if (insert.isEmpty()) return
        if (out.isEmpty()) out += WordRun(insert)
        else {
            val last = out.last()
            out[out.lastIndex] = last.copy(text = last.text + insert)
        }
    }

    private fun stickMarks(out: MutableList<WordRun>, marks: String) {
        if (marks.isEmpty()) return
        if (out.isEmpty()) out += WordRun("", beforeXml = marks)
        else {
            val last = out.last()
            out[out.lastIndex] = last.copy(afterXml = last.afterXml + marks)
        }
    }

    private fun expand(): List<Pair<Char, WordRun>> = buildList {
        runs.forEach { run ->
            if (run.text.isEmpty()) return@forEach
            run.text.forEachIndexed { index, c ->
                val carrier = run.copy(
                    text = "",
                    beforeXml = if (index == 0) run.beforeXml else "",
                    afterXml = if (index == run.text.lastIndex) run.afterXml else "",
                )
                add(c to carrier)
            }
        }
    }

    private fun regroup(chars: List<Pair<Char, WordRun>>): List<WordRun> {
        if (chars.isEmpty()) return listOf(runs.firstOrNull()?.copy(text = "") ?: WordRun(""))
        val out = mutableListOf<WordRun>()
        for ((c, src) in chars) {
            val last = out.lastOrNull()
            if (last != null && sameStyle(last, src)) {
                out[out.lastIndex] = last.copy(
                    text = last.text + c,
                    afterXml = last.afterXml + src.afterXml,
                )
            } else {
                out += src.copy(text = c.toString())
            }
        }
        return out
    }

    private fun sameStyle(a: WordRun, b: WordRun): Boolean =
        a.bold == b.bold && a.italic == b.italic && a.underline == b.underline &&
            a.extraRpr == b.extraRpr && a.styleName == b.styleName && a.rtfPrefix == b.rtfPrefix &&
            a.styleBold == b.styleBold && a.styleItalic == b.styleItalic && a.styleUnderline == b.styleUnderline

    enum class Mark {
        BOLD, ITALIC, UNDERLINE;

        fun of(run: WordRun): Boolean = when (this) {
            BOLD -> run.bold
            ITALIC -> run.italic
            UNDERLINE -> run.underline
        }

        fun set(run: WordRun, on: Boolean): WordRun = when (this) {
            BOLD -> run.copy(bold = on)
            ITALIC -> run.copy(italic = on)
            UNDERLINE -> run.copy(underline = on)
        }
    }
}

data class WordDoc(
    val paragraphs: List<WordParagraph>,
    val kind: Kind,
    val sectPrXml: String = "",
    val declsXml: String = "",
) {
    enum class Kind { DOCX, ODT, RTF }

    fun plain(): String = paragraphs.joinToString("\n") { it.plain() }
}

sealed class WordOpen {
    data class Editable(val doc: WordDoc) : WordOpen()
    data class ReadOnly(val text: String, val note: String) : WordOpen()
}
