package de.darkatra.bfme2.refpack

import de.darkatra.bfme2.InvalidDataException
import de.darkatra.bfme2.readUByte
import de.darkatra.bfme2.refpack.RefPackConstants.MAGIC_HEADER_BYTE
import de.darkatra.bfme2.refpack.RefPackConstants.MAX_BYTES_READ_COUNT
import de.darkatra.bfme2.refpack.RefPackConstants.MAX_REFERENCED_DATA_DISTANCE
import de.darkatra.bfme2.refpack.RefPackConstants.WINDOW_SIZE
import java.io.EOFException
import java.io.InputStream
import java.util.Objects
import kotlin.math.max
import kotlin.math.min

/**
 * Allows reading RefPack compressed data.
 *
 * Heavily inspired by https://github.com/OpenSAGE/OpenSAGE/blob/master/src/OpenSage.FileFormats.RefPack/RefPackStream.cs
 */
class RefPackInputStream(
    private val inputStream: InputStream
) : InputStream() {

    private val decompressedSize: Int
    private var buffer = ByteArray(0)
    private var currentPosition: Int = 0
    private var nextPosition: Int = 0
    private var reachedEndOfFile: Boolean = false
    private val readBuffer = ByteArray(1)

    init {
        // read flags
        val flags = inputStream.readUByte()
        if (flags and 0b00111110u.toUByte() != Flags.DEFAULT.uByte) {
            throw InvalidDataException("Invalid flags: 0x${flags.toHexString()}")
        }

        val unknownSporeFlagIsPresent = Flags.UNKNOWN.isPresent(flags)
        val largeFilesFlagPresent = Flags.USE_32BIT_SIZE_HEADER.isPresent(flags)
        val compressedSizePresent = Flags.STORES_COMPRESSED_SIZE.isPresent(flags)

        if (!largeFilesFlagPresent && unknownSporeFlagIsPresent) {
            throw InvalidDataException("The UNKNOWN (Spore) flag is only supported if the USE_32BIT_SIZE_HEADER flag is set.")
        }

        // check magic header byte
        val secondByte = inputStream.readUByte()
        if (secondByte != MAGIC_HEADER_BYTE) {
            throw InvalidDataException("Second byte is not equal to the expected header byte (0xFB).")
        }

        // skip compressedSize bytes, we don't need that information
        if (compressedSizePresent) {
            inputStream.skipNBytes(if (largeFilesFlagPresent) 4 else 3)
        }

        // read uncompressed size
        decompressedSize = readBigEndianSize(largeFilesFlagPresent)
        if (decompressedSize < 0) {
            throw InvalidDataException("Decompressed size exceeds the max supported size of ${Int.MAX_VALUE} bytes.")
        }
    }

    override fun read(): Int {
        // Read a single byte of compressed data
        val len = read(readBuffer, 0, 1)
        if (len <= 0) return -1
        return (readBuffer[0].toInt() and 0xFF)
    }

    override fun read(output: ByteArray, offset: Int, count: Int): Int {
        Objects.checkFromIndexSize(offset, count, output.size)
        if (count == 0) {
            return 0
        }

        val actualCount = min(min(count, MAX_BYTES_READ_COUNT), decompressedSize - currentPosition)
        if (actualCount == 0) {
            return -1
        }

        while (!reachedEndOfFile && currentPosition + actualCount > nextPosition) {
            executeCommand()
        }

        if (currentPosition + actualCount > nextPosition) {
            throw InvalidDataException("Compressed data ended after $nextPosition of $decompressedSize bytes.")
        }

        copyTo(currentPosition, output, offset, actualCount)
        currentPosition += actualCount

        return actualCount
    }

    override fun available(): Int {
        return nextPosition - currentPosition
    }

    override fun close() {
        inputStream.close()
    }

    private fun executeCommand() {
        val byte1 = inputStream.readUByte().toInt()
        if (byte1 and 0x80 == 0) {
            execute2ByteCommand(byte1)
        } else if (byte1 and 0x40 == 0) {
            execute3ByteCommand(byte1)
        } else if (byte1 and 0x20 == 0) {
            execute4ByteCommand(byte1)
        } else {
            if (byte1 < 0xFC) {
                execute1ByteCommand(byte1)
            } else {
                execute1ByteCommandAndStop(byte1)
            }
        }
    }

    private fun execute2ByteCommand(byte1: Int) {
        val byte2 = inputStream.readUByte().toInt()
        val proceedingDataLength = byte1 and 0x03
        copyProceeding(proceedingDataLength)
        val referencedDataLength = ((byte1 and 0x1C) shr 2) + 3
        val referencedDataDistance = ((byte1 and 0x60) shl 3) + byte2 + 1
        copyReferencedData(referencedDataLength, referencedDataDistance)
    }

    private fun execute3ByteCommand(byte1: Int) {
        val byte2 = inputStream.readUByte().toInt()
        val byte3 = inputStream.readUByte().toInt()
        val proceedingDataLength: Int = byte2 and 0xC0 shr 6
        copyProceeding(proceedingDataLength)
        val referencedDataLength = (byte1 and 0x3F) + 4
        val referencedDataDistance: Int = ((byte2 and 0x3F) shl 8) + byte3 + 1
        copyReferencedData(referencedDataLength, referencedDataDistance)
    }

    private fun execute4ByteCommand(byte1: Int) {
        val byte2 = inputStream.readUByte().toInt()
        val byte3 = inputStream.readUByte().toInt()
        val byte4 = inputStream.readUByte().toInt()
        val proceedingDataLength = byte1 and 0x03
        copyProceeding(proceedingDataLength)
        val referencedDataLength: Int = ((byte1 and 0x0C) shl 6) + byte4 + 5
        val referencedDataDistance: Int = ((byte1 and 0x10) shl 12) + (byte2 shl 8) + byte3 + 1
        copyReferencedData(referencedDataLength, referencedDataDistance)
    }

    private fun execute1ByteCommand(byte1: Int) {
        val proceedingDataLength = ((byte1 and 0x1F) + 1) shl 2
        copyProceeding(proceedingDataLength)
    }

    private fun execute1ByteCommandAndStop(byte1: Int) {
        val proceedingDataLength = byte1 and 0x03
        copyProceeding(proceedingDataLength)
        reachedEndOfFile = true
    }

    private fun copyProceeding(proceedingDataLength: Int) {
        if (proceedingDataLength > 112) {
            throw InvalidDataException("ProceedingDataLength is greater than 112")
        }
        ensureCapacity(proceedingDataLength)

        val readBytes = readFrom(nextPosition, proceedingDataLength)
        if (readBytes != proceedingDataLength) {
            throw EOFException("Unexpected end of input stream")
        }

        nextPosition += proceedingDataLength
    }

    private fun copyReferencedData(referencedDataLength: Int, referencedDataDistance: Int) {
        if (referencedDataDistance > nextPosition) {
            throw InvalidDataException("ReferencedDataDistance > nextPosition")
        }
        if (referencedDataDistance <= 0) {
            throw InvalidDataException("ReferencedDataDistance <= 0")
        }

        // max value for referencedDataDistance is 131072
        if (referencedDataDistance > MAX_REFERENCED_DATA_DISTANCE) {
            throw InvalidDataException("Exceeded max value for referencedDataDistance ($MAX_REFERENCED_DATA_DISTANCE)")
        }

        ensureCapacity(referencedDataLength)

        // copy bytes 1 at a time because it's valid for the referenced data pointer to overflow into the initial value of the output data pointer
        copyFromReferencedData(referencedDataDistance, referencedDataLength)
    }

    private fun ensureCapacity(length: Int) {
        if (length > decompressedSize - nextPosition) {
            throw InvalidDataException("Decompressed data exceeds the declared size of $decompressedSize bytes.")
        }

        // grow the buffer with the actually decompressed data, the declared size could force a huge allocation
        val requiredSize = nextPosition + length
        if (requiredSize > buffer.size && buffer.size < WINDOW_SIZE) {
            buffer = buffer.copyOf(min(max(requiredSize, buffer.size * 2), WINDOW_SIZE))
        }
    }

    private fun readFrom(offset: Int, count: Int): Int {
        return if (offset % WINDOW_SIZE + count > WINDOW_SIZE) {
            val numBytesToWriteAtEnd = WINDOW_SIZE - offset % WINDOW_SIZE
            var bytesRead = inputStream.readNBytes(buffer, offset % WINDOW_SIZE, numBytesToWriteAtEnd)
            bytesRead += inputStream.readNBytes(buffer, 0, count - numBytesToWriteAtEnd)
            bytesRead
        } else {
            inputStream.readNBytes(buffer, offset % WINDOW_SIZE, count)
        }
    }

    private fun copyTo(sourceOffset: Int, destinationBuffer: ByteArray, destinationOffset: Int, count: Int) {
        if (sourceOffset % WINDOW_SIZE + count > WINDOW_SIZE) {
            val numBytesToReadAtEnd = WINDOW_SIZE - sourceOffset % WINDOW_SIZE
            System.arraycopy(buffer, sourceOffset % WINDOW_SIZE, destinationBuffer, destinationOffset, numBytesToReadAtEnd)
            System.arraycopy(buffer, 0, destinationBuffer, destinationOffset + numBytesToReadAtEnd, count - numBytesToReadAtEnd)
        } else {
            System.arraycopy(buffer, sourceOffset % WINDOW_SIZE, destinationBuffer, destinationOffset, count)
        }
    }

    private fun copyFromReferencedData(referencedDataDistance: Int, count: Int) {
        var referencedDataIndex = nextPosition - referencedDataDistance

        // use a simple loop when referencedDataDistance is small and the referenced data overlaps with the current position.
        if (referencedDataDistance < 3 && referencedDataDistance < count) {
            repeat(count) {
                buffer[nextPosition++ % WINDOW_SIZE] = buffer[referencedDataIndex++ % WINDOW_SIZE]
            }
            return
        }

        var totalBytesRemaining = count
        while (totalBytesRemaining > 0) {
            val totalBytesToCopy = min(totalBytesRemaining, referencedDataDistance)

            var currentSourceOffset = referencedDataIndex % WINDOW_SIZE
            var currentDestinationOffset = nextPosition % WINDOW_SIZE
            var numBytesRemaining = totalBytesToCopy

            while (numBytesRemaining > 0) {
                val numBytesToCopy = min(min(WINDOW_SIZE - currentSourceOffset, WINDOW_SIZE - currentDestinationOffset), numBytesRemaining)
                System.arraycopy(buffer, currentSourceOffset, buffer, currentDestinationOffset, numBytesToCopy)
                numBytesRemaining -= numBytesToCopy

                if (numBytesRemaining > 0) {
                    currentSourceOffset = (currentSourceOffset + numBytesToCopy) % WINDOW_SIZE
                    currentDestinationOffset = (currentDestinationOffset + numBytesToCopy) % WINDOW_SIZE
                }
            }

            nextPosition += totalBytesToCopy
            totalBytesRemaining -= totalBytesToCopy
        }
    }

    private fun readBigEndianSize(largeFilesFlagPresent: Boolean): Int {
        val count = when {
            largeFilesFlagPresent -> 4
            else -> 3
        }
        val bytes = inputStream.readNBytes(count)
        if (bytes.size != count) {
            throw EOFException("Unexpected end of input stream")
        }
        return bytes.map { it.toInt() and 0xFF }.reduce { acc, byte -> acc shl 8 or byte }
    }
}
