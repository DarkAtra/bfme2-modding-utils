package de.darkatra.bfme2.big

import com.google.common.io.ByteStreams
import de.darkatra.bfme2.SkippingInputStream
import java.io.EOFException
import java.io.FilterInputStream
import kotlin.io.path.inputStream

internal class BigArchiveEntryInputStream(
    private val bigArchiveEntry: BigArchiveEntry
) : FilterInputStream(
    ByteStreams.limit(
        SkippingInputStream(
            bigArchiveEntry.archive.path.inputStream().buffered(),
            bigArchiveEntry.offset.toLong()
        ),
        bigArchiveEntry.size.toLong()
    )
) {

    private var remaining = bigArchiveEntry.size.toLong()

    override fun read(): Int {
        val byte = super.read()
        if (byte == -1) {
            ensureFullyRead()
        } else {
            remaining--
        }
        return byte
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val bytesRead = super.read(b, off, len)
        if (bytesRead == -1) {
            ensureFullyRead()
        } else {
            remaining -= bytesRead
        }
        return bytesRead
    }

    override fun skip(n: Long): Long {
        return super.skip(n).also { remaining -= it }
    }

    private fun ensureFullyRead() {
        if (remaining > 0) {
            throw EOFException("Big archive entry '${bigArchiveEntry.name}' ended $remaining bytes before its expected size of ${bigArchiveEntry.size} bytes.")
        }
    }
}
