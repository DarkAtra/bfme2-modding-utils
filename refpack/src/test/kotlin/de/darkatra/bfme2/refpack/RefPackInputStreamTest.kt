package de.darkatra.bfme2.refpack

import de.darkatra.bfme2.InvalidDataException
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import kotlin.random.Random

class RefPackInputStreamTest {

    @Test
    fun `should read refpack compressed file`() {

        val inputStream = TestUtils.getInputStream(TestUtils.REFPACK_COMPRESSED)

        val actual = RefPackInputStream(inputStream).use { it.readAllBytes() }
        val expected = TestUtils.getInputStream(TestUtils.UNCOMPRESSED).use { it.readAllBytes() }

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `should read refpack compressed file byte by byte`() {

        val inputStream = TestUtils.getInputStream(TestUtils.REFPACK_COMPRESSED)

        val actual = ByteArrayOutputStream().use { output ->
            RefPackInputStream(inputStream).use { refPackInputStream ->
                var curByte: Int
                while (refPackInputStream.read().also { curByte = it } != -1) {
                    output.write(curByte)
                }
            }
            output.toByteArray()
        }
        val expected = TestUtils.getInputStream(TestUtils.UNCOMPRESSED).use { it.readAllBytes() }

        assertThat(actual).isEqualTo(expected)
    }

    @Test
    fun `should skip decompressed bytes`() {

        val inputStream = TestUtils.getInputStream(TestUtils.REFPACK_COMPRESSED)

        val actual = RefPackInputStream(inputStream).use {
            it.skipNBytes(100)
            it.readAllBytes()
        }
        val expected = TestUtils.getInputStream(TestUtils.UNCOMPRESSED).use { it.readAllBytes() }

        assertThat(actual).isEqualTo(expected.copyOfRange(100, expected.size))
    }

    @Test
    fun `should not support mark and reset`() {

        RefPackInputStream(TestUtils.getInputStream(TestUtils.REFPACK_COMPRESSED)).use {
            assertThat(it.markSupported()).isFalse()
            it.mark(10)
            it.readNBytes(5)
            assertThrows<IOException> {
                it.reset()
            }
        }
    }

    @Test
    fun `should return zero when reading zero bytes`() {

        RefPackInputStream(TestUtils.getInputStream(TestUtils.REFPACK_COMPRESSED)).use {
            assertThat(it.read(ByteArray(10), 0, 0)).isZero()
        }
    }

    @Test
    fun `should fail to read truncated refpack compressed data`() {

        val compressed = TestUtils.getInputStream(TestUtils.REFPACK_COMPRESSED).use { it.readAllBytes() }
        val truncated = compressed.copyOfRange(0, compressed.size / 2)

        assertThrows<EOFException> {
            RefPackInputStream(truncated.inputStream()).use { it.readAllBytes() }
        }
    }

    @Test
    fun `should fail to read refpack compressed data that ends before the declared size`() {

        val compressed = withDeclaredSizeChangedBy(1)

        assertThrows<InvalidDataException> {
            RefPackInputStream(compressed.inputStream()).use { it.readAllBytes() }
        }
    }

    @Test
    fun `should fail to read refpack compressed data with commands that exceed the declared size`() {

        val compressed = withDeclaredSizeChangedBy(-100)

        assertThrows<InvalidDataException> {
            RefPackInputStream(compressed.inputStream()).use { it.readAllBytes() }
        }
    }

    @Test
    fun `should not allocate the declared decompressed size upfront`() {

        // 32 bit size header declaring Int.MAX_VALUE decompressed bytes without any compressed data
        val header = byteArrayOf(0x90.toByte(), 0xFB.toByte(), 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())

        val refPackInputStreams = List(1000) { RefPackInputStream(header.inputStream()) }

        assertThrows<EOFException> {
            refPackInputStreams.first().read()
        }
    }

    @Test
    fun `should read refpack compressed data of multiple megabytes`() {

        val random = Random(42)
        val expected = ByteArray(2 * 1024 * 1024) { i -> (random.nextInt(16) + i / 4096).toByte() }

        val compressed = ByteArrayOutputStream().also { output ->
            RefPackOutputStream(output).use { it.write(expected) }
        }.toByteArray()

        val actual = RefPackInputStream(compressed.inputStream()).use { it.readAllBytes() }

        assertThat(actual).isEqualTo(expected)
    }

    private fun withDeclaredSizeChangedBy(delta: Int): ByteArray {

        val compressed = TestUtils.getInputStream(TestUtils.REFPACK_COMPRESSED).use { it.readAllBytes() }

        // the test file uses a 3 byte big endian size header after the flags and the magic byte
        val declaredSize = (compressed[2].toInt() and 0xFF shl 16) or (compressed[3].toInt() and 0xFF shl 8) or (compressed[4].toInt() and 0xFF)
        val newSize = declaredSize + delta
        compressed[2] = (newSize shr 16).toByte()
        compressed[3] = (newSize shr 8).toByte()
        compressed[4] = newSize.toByte()

        return compressed
    }
}
