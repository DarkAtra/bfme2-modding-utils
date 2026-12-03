package de.darkatra.bfme2.map.serialization

import com.google.common.collect.HashBasedTable
import com.google.common.collect.Table
import com.google.common.io.ByteStreams
import de.darkatra.bfme2.InvalidDataException
import de.darkatra.bfme2.map.MapFileCompression
import de.darkatra.bfme2.map.posteffect.PostEffect
import de.darkatra.bfme2.toLittleEndianInt
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.io.ByteArrayOutputStream
import java.util.stream.Stream

class MapFileWriterTest {

    @Test
    fun `should fail to write map with a fixed size list of the wrong size`() {

        val parsedMapFile = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read)
        val editedMapFile = parsedMapFile.copy(
            globalLighting = parsedMapFile.globalLighting.copy(
                lightingConfigurations = parsedMapFile.globalLighting.lightingConfigurations.dropLast(1)
            )
        )

        assertThrows<InvalidDataException> {
            ByteArrayOutputStream().use { MapFileWriter().write(it, editedMapFile, MapFileCompression.UNCOMPRESSED) }
        }
    }

    @Test
    fun `should fail to write map with more list entries than the size type allows`() {

        val parsedMapFile = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read)
        val editedMapFile = parsedMapFile.copy(
            postEffects = parsedMapFile.postEffects.copy(
                postEffects = List(256) { PostEffect(name = "effect", blendFactor = 1f, lookupImage = "image") }
            )
        )

        assertThrows<InvalidDataException> {
            ByteArrayOutputStream().use { MapFileWriter().write(it, editedMapFile, MapFileCompression.UNCOMPRESSED) }
        }
    }

    @Test
    fun `should write and read map with more than 127 entries in a byte sized list`() {

        val parsedMapFile = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read)
        val editedMapFile = parsedMapFile.copy(
            postEffects = parsedMapFile.postEffects.copy(
                postEffects = List(255) { PostEffect(name = "effect", blendFactor = 1f, lookupImage = "image") }
            )
        )

        val writtenBytes = ByteArrayOutputStream().use {
            MapFileWriter().write(it, editedMapFile, MapFileCompression.UNCOMPRESSED)
            it.toByteArray()
        }

        val writtenMapFile = writtenBytes.inputStream().use(MapFileReader()::read)

        assertThat(writtenMapFile.postEffects.postEffects).hasSize(255)
        assertThat(writtenMapFile).isEqualTo(editedMapFile)
    }

    @Test
    fun `should fail to create blend tile data with blend descriptions that do not match the blend count`() {

        val parsedMapFile = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read)
        val blendTileData = parsedMapFile.blendTileData

        assertThat(blendTileData.blendDescriptions).isNotEmpty()
        assertThrows<IllegalArgumentException> {
            blendTileData.copy(blendDescriptions = blendTileData.blendDescriptions.dropLast(1))
        }
    }

    @Test
    fun `should fail to create height map with an area that does not match its dimensions`() {

        val heightMap = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read).heightMap

        assertThrows<IllegalArgumentException> {
            heightMap.copy(area = heightMap.area + 1u)
        }
    }

    @Test
    fun `should fail to create height map with elevations that do not match its dimensions`() {

        val heightMap = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read).heightMap

        assertThrows<IllegalArgumentException> {
            heightMap.copy(elevations = HashBasedTable.create(heightMap.elevations).also { it.remove(0u, 0u) })
        }
    }

    @Test
    fun `should fail to create map with blend tile data that does not match the height map dimensions`() {

        val parsedMapFile = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read)
        val blendTileData = parsedMapFile.blendTileData

        assertThrows<IllegalArgumentException> {
            parsedMapFile.copy(blendTileData = blendTileData.copy(tiles = HashBasedTable.create(blendTileData.tiles).also { it.remove(0u, 0u) }))
        }
    }

    @Test
    fun `should write and read map with a resized height map`() {

        val parsedMapFile = TestUtils.getInputStream(TestUtils.UNCOMPRESSED_MAP_PATH).use(MapFileReader()::read)
        val heightMap = parsedMapFile.heightMap
        val width = heightMap.width - 1u
        val area = width * heightMap.height

        val editedMapFile = parsedMapFile.copy(
            heightMap = heightMap.copy(width = width, area = area, elevations = heightMap.elevations.croppedTo(width)),
            blendTileData = with(parsedMapFile.blendTileData) {
                copy(
                    numberOfTiles = area,
                    tiles = tiles.croppedTo(width),
                    blends = blends.croppedTo(width),
                    threeWayBlends = threeWayBlends.croppedTo(width),
                    cliffTextures = cliffTextures.croppedTo(width),
                    impassability = impassability.croppedTo(width),
                    impassabilityToPlayers = impassabilityToPlayers.croppedTo(width),
                    passageWidths = passageWidths.croppedTo(width),
                    taintability = taintability.croppedTo(width),
                    extraPassability = extraPassability.croppedTo(width),
                    flammability = flammability.croppedTo(width),
                    visibility = visibility.croppedTo(width)
                )
            }
        )

        val writtenBytes = ByteArrayOutputStream().use {
            MapFileWriter().write(it, editedMapFile, MapFileCompression.UNCOMPRESSED)
            it.toByteArray()
        }

        val writtenMapFile = writtenBytes.inputStream().use(MapFileReader()::read)

        assertThat(writtenMapFile.heightMap.width).isEqualTo(width)
        assertThat(writtenMapFile).isEqualTo(editedMapFile)
    }

    @Test
    fun `should have the same byte size when writing uncompressed maps`() {

        val mapFilePath = TestUtils.UNCOMPRESSED_MAP_PATH
        val expectedMapFileSize = TestUtils.getInputStream(mapFilePath).use(ByteStreams::exhaust)
        val parsedMapFile = TestUtils.getInputStream(mapFilePath).use(MapFileReader()::read)

        val mapFileOutputStream = ByteArrayOutputStream().use {
            MapFileWriter().write(it, parsedMapFile, MapFileCompression.UNCOMPRESSED)
            it
        }

        assertThat(mapFileOutputStream.size()).isEqualTo(expectedMapFileSize)
    }

    @Test
    fun `should have the same file size after fourCC when writing zlib compressed maps`() {

        val mapFilePath = TestUtils.ZLIB_COMPRESSED_MAP_PATH

        // fileSize in file (after the initial fourCC) - original map
        val expectedFileSizeAfterFourCC = TestUtils.getInputStream(mapFilePath).use {
            it.readBytes()
        }.drop(4).take(4).toByteArray().toLittleEndianInt()

        // fileSize in file (after the initial fourCC) - edited map
        val actualFileSizeAfterFourCC = ByteArrayOutputStream().use {
            MapFileWriter().write(it, TestUtils.getInputStream(mapFilePath).use(MapFileReader()::read), MapFileCompression.ZLIB)
            it.toByteArray()
        }.drop(4).take(4).toByteArray().toLittleEndianInt()

        assertThat(actualFileSizeAfterFourCC).isEqualTo(expectedFileSizeAfterFourCC)
        assertThat(actualFileSizeAfterFourCC).isEqualTo(10059841)
    }

    @ParameterizedTest
    @MethodSource("mapsToRoundtrip")
    fun `should produce identical map file when writing a parsed map without compression`(mapPath: String) {

        val parsedMapFile = TestUtils.getInputStream(mapPath).use(MapFileReader()::read)

        val writtenBytes = ByteArrayOutputStream().use {
            MapFileWriter().write(it, parsedMapFile, MapFileCompression.UNCOMPRESSED)
            it.toByteArray()
        }

        val writtenMapFile = writtenBytes.inputStream().use(MapFileReader()::read)

        assertThat(writtenMapFile).isEqualTo(parsedMapFile)
    }

    @ParameterizedTest
    @MethodSource("mapsToRoundtrip")
    fun `should produce identical map file when writing a parsed map with zlib compression`(mapPath: String) {

        val parsedMapFile = TestUtils.getInputStream(mapPath).use(MapFileReader()::read)

        val writtenBytes = ByteArrayOutputStream().use {
            MapFileWriter().write(it, parsedMapFile, MapFileCompression.ZLIB)
            it.toByteArray()
        }

        val writtenMapFile = writtenBytes.inputStream().use(MapFileReader()::read)

        assertThat(writtenMapFile).isEqualTo(parsedMapFile)
    }

    @ParameterizedTest
    @MethodSource("mapsToRoundtrip")
    fun `should produce identical map file when writing a parsed map with refpack compression`(mapPath: String) {

        val parsedMapFile = TestUtils.getInputStream(mapPath).use(MapFileReader()::read)

        val writtenBytes = ByteArrayOutputStream().use {
            MapFileWriter().write(it, parsedMapFile, MapFileCompression.REFPACK)
            it.toByteArray()
        }

        val writtenMapFile = writtenBytes.inputStream().use(MapFileReader()::read)

        assertThat(writtenMapFile).isEqualTo(parsedMapFile)
    }

    private fun <V : Any> Table<UInt, UInt, V>.croppedTo(width: UInt): Table<UInt, UInt, V> {
        return HashBasedTable.create(this).also { table -> table.rowKeySet().filter { it >= width }.forEach { table.rowMap().remove(it) } }
    }

    companion object {
        @JvmStatic
        fun mapsToRoundtrip(): Stream<String> {
            return Stream.of(
                TestUtils.UNCOMPRESSED_MAP_PATH,
                "/maps/bfme2-rotwk/map mp harlindon.refpack",
                "/maps/bfme2-rotwk/map mp harlond.zlib",
                "/maps/bfme2-rotwk/map mp midgewater.zlib",
                "/maps/bfme2-rotwk/map mp westmarch.zlib",
                "/maps/bfme2-rotwk/map wor osgiliath.zlib",
                "/maps/bfme2-rotwk/cin amon sul - castle pan.map"
            )
        }
    }
}
