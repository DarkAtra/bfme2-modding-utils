package de.darkatra.bfme2.assetdat

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.EOFException

class InputStreamExtensionsTest {

    @Test
    fun `should read UByte prefixed string`() {

        val bytes = byteArrayOf(2, 97, 98)

        assertThat(ByteArrayInputStream(bytes).use { it.readUBytePrefixedString() }).isEqualTo("ab")
    }

    @Test
    fun `should fail to read UByte prefixed string that ends before its length`() {

        val bytes = byteArrayOf(5, 97, 98)

        assertThrows<EOFException> {
            ByteArrayInputStream(bytes).use { it.readUBytePrefixedString() }
        }
    }
}
