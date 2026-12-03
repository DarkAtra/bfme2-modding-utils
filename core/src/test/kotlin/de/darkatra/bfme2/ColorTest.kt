package de.darkatra.bfme2

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

internal class ColorTest {

    @Test
    internal fun `should create color from components`() {

        val color = Color(red = 0x11u, green = 0x22u, blue = 0xFFu, alpha = 0x80u)

        assertThat(color.rgba).isEqualTo(0x801122FFu)
        assertThat(color.red).isEqualTo(0x11u)
        assertThat(color.green).isEqualTo(0x22u)
        assertThat(color.blue).isEqualTo(0xFFu)
        assertThat(color.alpha).isEqualTo(0x80u)
    }

    @Test
    internal fun `should fail to create color with components outside of the expected range`() {

        assertThrows<IllegalArgumentException> { Color(red = 256u, green = 0u, blue = 0u) }
        assertThrows<IllegalArgumentException> { Color(red = 0u, green = 256u, blue = 0u) }
        assertThrows<IllegalArgumentException> { Color(red = 0u, green = 0u, blue = 256u) }
        assertThrows<IllegalArgumentException> { Color(red = 0u, green = 0u, blue = 0u, alpha = 256u) }
    }
}
