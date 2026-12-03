package de.darkatra.bfme2.assetdat

import de.darkatra.bfme2.InvalidDataException
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream

class OutputStreamExtensionsTest {

    @Test
    fun `should write UByte prefixed string with ISO-8859-1 encoding`() {

        val outputStream = ByteArrayOutputStream()

        outputStream.use { it.writeUBytePrefixedString("H\u00e9") }

        assertThat(outputStream.toByteArray()).isEqualTo(byteArrayOf(2, 72, 0xE9.toByte()))
    }

    @Test
    fun `should not write UByte prefixed string with characters that can not be encoded`() {

        val outputStream = ByteArrayOutputStream()

        assertThrows<InvalidDataException> {
            outputStream.use { it.writeUBytePrefixedString("\u20ac") }
        }
        assertThat(outputStream.toByteArray()).isEmpty()
    }
}
