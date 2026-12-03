package de.darkatra.bfme2.map.serialization

import com.google.common.io.CountingInputStream
import de.darkatra.bfme2.map.serialization.postprocessing.NoopPostProcessor
import de.darkatra.bfme2.map.serialization.preprocessing.NoopPreProcessor
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

class UShortPrefixedStringSerdeTest {

    private val serde = UShortPrefixedStringSerde(SerializationContext(debugMode = false), NoopPreProcessor(), NoopPostProcessor())

    @Test
    fun `should roundtrip string with non-ascii characters`() {

        val bytes = ByteArrayOutputStream().use {
            serde.serialize(it, "H\u00e9")
            it.toByteArray()
        }

        assertThat(bytes).hasSize(serde.calculateDataSection("H\u00e9").size.toInt())
        assertThat(CountingInputStream(bytes.inputStream()).use(serde::deserialize)).isEqualTo("H\u00e9")
    }
}
