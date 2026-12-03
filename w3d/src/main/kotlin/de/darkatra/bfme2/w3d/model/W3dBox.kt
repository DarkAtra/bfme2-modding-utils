package de.darkatra.bfme2.w3d.model

import de.darkatra.bfme2.Color
import de.darkatra.bfme2.ExperimentalApi
import de.darkatra.bfme2.InvalidDataException
import de.darkatra.bfme2.Vector3
import de.darkatra.bfme2.readByte
import de.darkatra.bfme2.readFloat
import de.darkatra.bfme2.readNullTerminatedString
import de.darkatra.bfme2.readUByte
import de.darkatra.bfme2.readUInt
import java.io.InputStream

@ExperimentalApi
data class W3dBox(
    @ExperimentalApi
    val version: UInt,
    @ExperimentalApi
    val boxType: W3dBoxType,
    @ExperimentalApi
    val collisionFlags: W3dBoxCollisionType,
    @ExperimentalApi
    val name: String,
    @ExperimentalApi
    val color: Color,
    @ExperimentalApi
    val center: Vector3,
    @ExperimentalApi
    val extent: Vector3,
) : W3dPayload {

    internal companion object {

        internal fun read(inputStream: InputStream): W3dBox {

            val version = inputStream.readUInt()
            val flags = inputStream.readUInt()
            val name = inputStream.readNullTerminatedString(fixedLength = 32u)
            val r = inputStream.readUByte().toUInt()
            val g = inputStream.readUByte().toUInt()
            val b = inputStream.readUByte().toUInt()
            val unusedAlpha = inputStream.readByte()
            if (unusedAlpha != 0.toByte()) {
                throw InvalidDataException("Expected unusedAlpha to be 0 reading W3dBox.")
            }

            return W3dBox(
                version = version,
                boxType = W3dBoxType.ofUByte((flags and 0b11u).toUByte()),
                collisionFlags = W3dBoxCollisionType.ofUInt(flags and 0xFF0u),
                name = name,
                color = Color(
                    red = r,
                    green = g,
                    blue = b,
                ),
                center = Vector3(
                    x = inputStream.readFloat(),
                    y = inputStream.readFloat(),
                    z = inputStream.readFloat(),
                ),
                extent = Vector3(
                    x = inputStream.readFloat(),
                    y = inputStream.readFloat(),
                    z = inputStream.readFloat(),
                ),
            )
        }
    }
}
