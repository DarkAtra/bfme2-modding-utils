package de.darkatra.bfme2.map.serialization

import com.google.common.io.CountingInputStream
import de.darkatra.bfme2.Color
import de.darkatra.bfme2.map.serialization.postprocessing.NoopPostProcessor
import de.darkatra.bfme2.map.serialization.preprocessing.NoopPreProcessor
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class FourByteColorSerdeTest {

    @Test
    fun `should read color components greater than 127`() {

        val serde = FourByteColorSerde(SerializationContext(debugMode = false), NoopPreProcessor(), NoopPostProcessor())
        val bytes = byteArrayOf(0xF0.toByte(), 0x80.toByte(), 0x01, 0x00)

        val color = CountingInputStream(bytes.inputStream()).use(serde::deserialize)

        assertThat(color).isEqualTo(Color(red = 0xF0u, green = 0x80u, blue = 0x01u))
    }
}
