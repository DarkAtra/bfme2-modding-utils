package de.darkatra.bfme2.assetdat

import de.darkatra.bfme2.InvalidDataException
import de.darkatra.bfme2.writeUByte
import java.io.OutputStream
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

internal fun OutputStream.writeUBytePrefixedString(string: String, charset: Charset = StandardCharsets.ISO_8859_1) {
    val bytes = try {
        charset.newEncoder().encode(CharBuffer.wrap(string)).let { buffer -> ByteArray(buffer.remaining()).also { buffer.get(it) } }
    } catch (e: CharacterCodingException) {
        throw InvalidDataException("The specified string '$string' can not be encoded as ${charset.name()}.", e)
    }
    val stringLength = when (charset) {
        StandardCharsets.UTF_16LE -> bytes.size / 2
        else -> bytes.size
    }
    if (stringLength.toUInt() > UByte.MAX_VALUE) {
        throw InvalidDataException("The specified string exceeds the max. allowed length of ${UByte.MAX_VALUE}.")
    }
    this.writeUByte(stringLength.toUByte())
    this.write(bytes)
}
