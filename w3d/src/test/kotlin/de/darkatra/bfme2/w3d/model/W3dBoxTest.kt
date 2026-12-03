@file:OptIn(ExperimentalApi::class)

package de.darkatra.bfme2.w3d.model

import de.darkatra.bfme2.Color
import de.darkatra.bfme2.ExperimentalApi
import de.darkatra.bfme2.writeFloat
import de.darkatra.bfme2.writeUInt
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

class W3dBoxTest {

    @Test
    fun `should read box with color components greater than 127`() {

        val bytes = ByteArrayOutputStream().use { output ->
            output.writeUInt(1u) // version
            output.writeUInt(W3dBoxType.ORIENTED.uByte.toUInt()) // flags
            output.write("box".toByteArray().copyOf(32)) // name
            output.write(byteArrayOf(0xF0.toByte(), 0x80.toByte(), 0x01, 0x00)) // color
            repeat(6) { output.writeFloat(1f) } // center and extent
            output.toByteArray()
        }

        val box = W3dBox.read(bytes.inputStream())

        assertThat(box.color).isEqualTo(Color(red = 0xF0u, green = 0x80u, blue = 0x01u))
    }
}
