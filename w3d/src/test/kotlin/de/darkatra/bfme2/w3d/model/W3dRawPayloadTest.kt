@file:OptIn(ExperimentalApi::class)

package de.darkatra.bfme2.w3d.model

import de.darkatra.bfme2.ExperimentalApi
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.EOFException

class W3dRawPayloadTest {

    @Test
    fun `should read raw payload`() {

        val payload = W3dRawPayload.read(ByteArrayInputStream(byteArrayOf(1, 2)), 2u)

        assertThat(payload.bytes).containsExactly(1, 2)
    }

    @Test
    fun `should fail to read raw payload that ends before its size`() {

        assertThrows<EOFException> {
            W3dRawPayload.read(ByteArrayInputStream(byteArrayOf(1, 2)), 4u)
        }
    }
}
