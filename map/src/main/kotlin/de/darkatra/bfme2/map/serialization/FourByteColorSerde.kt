package de.darkatra.bfme2.map.serialization

import com.google.common.io.CountingInputStream
import de.darkatra.bfme2.Color
import de.darkatra.bfme2.InvalidDataException
import de.darkatra.bfme2.map.serialization.model.DataSection
import de.darkatra.bfme2.map.serialization.model.DataSectionLeaf
import de.darkatra.bfme2.map.serialization.postprocessing.PostProcessor
import de.darkatra.bfme2.map.serialization.preprocessing.PreProcessor
import de.darkatra.bfme2.readByte
import de.darkatra.bfme2.readUByte
import de.darkatra.bfme2.writeByte
import io.goodforgod.graalvm.hint.annotation.ReflectionHint
import java.io.OutputStream

@ReflectionHint(ReflectionHint.AccessType.ALL_DECLARED_CONSTRUCTORS, ReflectionHint.AccessType.ALL_DECLARED_METHODS)
internal class FourByteColorSerde(
    private val context: SerializationContext,
    private val preProcessor: PreProcessor<Color>,
    private val postProcessor: PostProcessor<Color>
) : Serde<Color> {

    override fun calculateDataSection(data: Color): DataSection = DataSectionLeaf(4)

    override fun serialize(outputStream: OutputStream, data: Color) {
        preProcessor.preProcess(data, context).let {
            outputStream.writeByte(it.red.toByte())
            outputStream.writeByte(it.green.toByte())
            outputStream.writeByte(it.blue.toByte())
            outputStream.writeByte(0)
        }
    }

    override fun deserialize(inputStream: CountingInputStream): Color {

        val r = inputStream.readUByte().toUInt()
        val g = inputStream.readUByte().toUInt()
        val b = inputStream.readUByte().toUInt()

        val unusedAlpha = inputStream.readByte()
        if (unusedAlpha != 0.toByte()) {
            throw InvalidDataException("Expected unusedAlpha to be 0 using ${FourByteColorSerde::class.simpleName}.")
        }

        return Color(
            red = r,
            green = g,
            blue = b
        ).also {
            postProcessor.postProcess(it, context)
        }
    }
}
