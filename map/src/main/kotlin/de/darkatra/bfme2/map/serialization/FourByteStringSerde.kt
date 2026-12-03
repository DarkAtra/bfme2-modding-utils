package de.darkatra.bfme2.map.serialization

import com.google.common.io.CountingInputStream
import de.darkatra.bfme2.InvalidDataException
import de.darkatra.bfme2.map.serialization.model.DataSection
import de.darkatra.bfme2.map.serialization.model.DataSectionLeaf
import de.darkatra.bfme2.map.serialization.postprocessing.PostProcessor
import de.darkatra.bfme2.map.serialization.preprocessing.PreProcessor
import de.darkatra.bfme2.readNBytesExactly
import io.goodforgod.graalvm.hint.annotation.ReflectionHint
import java.io.OutputStream
import java.nio.charset.StandardCharsets

@ReflectionHint(ReflectionHint.AccessType.ALL_DECLARED_CONSTRUCTORS, ReflectionHint.AccessType.ALL_DECLARED_METHODS)
internal class FourByteStringSerde(
    private val context: SerializationContext,
    private val preProcessor: PreProcessor<String>,
    private val postProcessor: PostProcessor<String>
) : Serde<String> {

    override fun calculateDataSection(data: String): DataSection = DataSectionLeaf(4)

    override fun serialize(outputStream: OutputStream, data: String) {
        preProcessor.preProcess(data, context).let {
            if (it.length != 4) {
                throw InvalidDataException("Expected '$it' to have a length of exactly four characters.")
            }
            outputStream.write(it.toByteArray(StandardCharsets.UTF_8))
        }
    }

    override fun deserialize(inputStream: CountingInputStream): String {
        return inputStream.readNBytesExactly(4).toString(StandardCharsets.UTF_8).also {
            postProcessor.postProcess(it, context)
        }
    }
}
