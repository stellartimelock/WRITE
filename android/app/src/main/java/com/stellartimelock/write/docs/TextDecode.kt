// Copyright (c) 2026 StellarTimeLock. All rights reserved.
package com.stellartimelock.write.docs

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * Copied from stellartimelock/FILES main, commit d3ac731 (PR #48, FILES+ 2.6.2).
 * Not a shared module. Write does not depend on FILES.
 *
 * Turns the start of a file into text, or says it isn't text.
 */
object TextDecode {
    /**
     * [strict] is for files of unknown type: any invalid UTF-8 means "not text".
     * Known text types are decoded leniently. A NUL byte always means binary.
     */
    fun decode(bytes: ByteArray, strict: Boolean, cutShort: Boolean = false): String? {
        if (bytes.isEmpty()) return ""
        if (bytes.contains(0.toByte())) return null
        val body = if (cutShort) dropPartialTail(bytes) else bytes
        val action = if (strict) CodingErrorAction.REPORT else CodingErrorAction.REPLACE
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(action)
            .onUnmappableCharacter(action)
        return try {
            decoder.decode(ByteBuffer.wrap(body)).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }

    /** A read that stopped at a byte limit can split the last UTF-8 character; drop that piece. */
    internal fun dropPartialTail(bytes: ByteArray): ByteArray {
        var lead = bytes.lastIndex
        var continuation = 0
        while (lead >= 0 && continuation < 3 && bytes[lead].toInt() and 0xC0 == 0x80) {
            lead -= 1
            continuation += 1
        }
        if (lead < 0) return bytes
        val first = bytes[lead].toInt() and 0xFF
        val expected = when {
            first < 0x80 -> 1
            first shr 5 == 0x6 -> 2
            first shr 4 == 0xE -> 3
            first shr 3 == 0x1E -> 4
            else -> return bytes
        }
        return if (bytes.size - lead < expected) bytes.copyOf(lead) else bytes
    }
}
