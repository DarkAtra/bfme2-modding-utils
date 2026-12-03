package de.darkatra.bfme2.big

import java.io.ByteArrayOutputStream
import java.io.FilterOutputStream

internal class BigArchiveEntryOutputStream(
    private val bigArchiveEntry: BigArchiveEntry,
    private val outputStream: ByteArrayOutputStream
) : FilterOutputStream(outputStream) {

    override fun write(b: Int) {
        outputStream.write(b)
        updateEntry()
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        outputStream.write(b, off, len)
        updateEntry()
    }

    private fun updateEntry() {
        bigArchiveEntry.hasPendingChanges = true
        bigArchiveEntry.size = outputStream.size().toUInt()
    }
}
