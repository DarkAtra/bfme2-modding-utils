package de.darkatra.bfme2.assetdat.model

import com.google.common.io.ByteStreams
import de.darkatra.bfme2.assetdat.AssetDatFileReader
import de.darkatra.bfme2.assetdat.AssetDatFileWriter
import de.darkatra.bfme2.assetdat.TestUtils
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.stream.Stream

class AssetDatFileTest {

    private val assetDatFileReader = AssetDatFileReader()
    private val assetDatFileWriter = AssetDatFileWriter()

    @Test
    fun `should merge asset-1 and asset-2 into asset-merged`() {

        val asset1 = TestUtils.getInputStream("/assetdats/asset-1.dat").use(assetDatFileReader::read)

        assertThat(asset1.assets).hasSize(3)
        assertThat(asset1.assets.map { it.name }).containsExactlyInAnyOrder("exaragornanduril.tga", "guaragorn_rotk.tga", "guaragorn_skn.w3d")

        val asset2 = TestUtils.getInputStream("/assetdats/asset-2.dat").use(assetDatFileReader::read)

        assertThat(asset2.assets).hasSize(3)
        assertThat(asset2.assets.map { it.name }).containsExactlyInAnyOrder("gaduz.tga", "gaduz.w3d", "gaduzdrum.tga")

        val expectedAssetMerged = TestUtils.getInputStream("/assetdats/asset-1-2-merged.dat").use(assetDatFileReader::read)

        assertThat(expectedAssetMerged.assets).hasSize(6)
        assertThat(expectedAssetMerged.assets.map { it.name }).containsExactlyInAnyOrder(
            "gaduz.tga",
            "gaduz.w3d",
            "gaduzdrum.tga",
            "exaragornanduril.tga",
            "guaragorn_rotk.tga",
            "guaragorn_skn.w3d"
        )

        val assetMerged = asset1.merge(asset2)

        assertThat(assetMerged).isEqualTo(expectedAssetMerged)
    }

    @Test
    fun `should merge asset-2 and asset-3 overwriting existing assets`() {

        val asset2 = TestUtils.getInputStream("/assetdats/asset-2.dat").use(assetDatFileReader::read)

        assertThat(asset2.assets).hasSize(3)
        assertThat(asset2.assets.map { it.name }).containsExactlyInAnyOrder("gaduz.tga", "gaduz.w3d", "gaduzdrum.tga")
        assertThat(asset2.assets.find { it.name == "gaduz.w3d" }!!.assetEntries.sumOf { it.size }).isEqualTo(65282u)

        val asset3 = TestUtils.getInputStream("/assetdats/asset-3.dat").use(assetDatFileReader::read)

        assertThat(asset3.assets).hasSize(3)
        assertThat(asset3.assets.map { it.name }).containsExactlyInAnyOrder("gaduz.tga", "gaduz.w3d", "gaduzdrum2.tga")
        assertThat(asset3.assets.find { it.name == "gaduz.w3d" }!!.assetEntries.sumOf { it.size }).isEqualTo(65283u)

        val expectedAssetMerged = TestUtils.getInputStream("/assetdats/asset-2-3-merged.dat").use(assetDatFileReader::read)

        assertThat(expectedAssetMerged.assets).hasSize(4)
        assertThat(expectedAssetMerged.assets.map { it.name }).containsExactlyInAnyOrder(
            "gaduz.tga",
            "gaduz.w3d",
            "gaduzdrum.tga",
            "gaduzdrum2.tga",
        )
        assertThat(expectedAssetMerged.assets.find { it.name == "gaduz.w3d" }!!.assetEntries.sumOf { it.size }).isEqualTo(65283u)

        val assetMerged = asset2.merge(asset3)

        assertThat(assetMerged).isEqualTo(expectedAssetMerged)
    }

    @Test
    fun `should overwrite existing assets with a different case when merging`() {

        val originalAsset = Asset(
            name = "apt_CahClass_1.tga",
            fileTime = Instant.parse("2006-01-01T00:00:00Z"),
            assetEntries = listOf(AssetEntry(name = "apt_cahclass_1.tga", kind = AssetEntryKind.TEXTURE, offset = 0u, size = 0u, dependencyNames = emptyList()))
        )
        val modAsset = Asset(
            name = "apt_cahclass_1.tga",
            fileTime = Instant.parse("2024-01-01T00:00:00Z"),
            assetEntries = listOf(AssetEntry(name = "apt_cahclass_1.tga", kind = AssetEntryKind.TEXTURE, offset = 0u, size = 0u, dependencyNames = emptyList()))
        )

        val assetMerged = AssetDatFile(assets = listOf(originalAsset)).merge(AssetDatFile(assets = listOf(modAsset)))

        assertThat(assetMerged.assets).containsExactly(modAsset)
    }

    @Test
    fun `should create assetdat with asset entries that belong to their asset`() {

        assertDoesNotThrow {
            AssetDatFile(
                assets = listOf(
                    asset(
                        "foo.w3d",
                        "FOO" to AssetEntryKind.HLOD,
                        "FOO.BODY" to AssetEntryKind.MESH,
                        "FOO.BOX" to AssetEntryKind.BOX,
                        "H*FOO" to AssetEntryKind.HIERARCHY,
                        "A*BAR_SKL.FOO" to AssetEntryKind.ANIMATION,
                    ),
                    asset("Foo.tga", "foo.tga" to AssetEntryKind.TEXTURE),
                    asset("foo.fx", "foo.fx" to AssetEntryKind.FX_SHADER),
                )
            )
        }
    }

    @ParameterizedTest
    @MethodSource("assetEntriesNotBelongingToTheirAsset")
    fun `should fail to create assetdat with asset entries that do not belong to their asset`(assetName: String, assetEntryName: String, kind: AssetEntryKind) {

        assertThrows<IllegalArgumentException> {
            AssetDatFile(assets = listOf(asset(assetName, assetEntryName to kind)))
        }
    }

    @Test
    fun `should fail to create assetdat with duplicate asset names`() {

        assertThrows<IllegalArgumentException> {
            AssetDatFile(assets = listOf(asset("foo.tga"), asset("FOO.tga")))
        }
    }

    @Test
    fun `should fail to create assetdat with duplicate asset entry names`() {

        assertThrows<IllegalArgumentException> {
            AssetDatFile(assets = listOf(asset("foo.w3d", "FOO.BODY" to AssetEntryKind.MESH, "foo.body" to AssetEntryKind.MESH)))
        }
    }

    @Test
    fun `should have the same byte size when writing a merged assetdat`() {

        val expectedFileSize = TestUtils.getInputStream("/assetdats/asset-2-3-merged.dat").use(ByteStreams::exhaust)
        val asset2 = TestUtils.getInputStream("/assetdats/asset-2.dat").use(assetDatFileReader::read)
        val asset3 = TestUtils.getInputStream("/assetdats/asset-3.dat").use(assetDatFileReader::read)

        val bytesWritten = ByteArrayOutputStream().use {
            assetDatFileWriter.write(it, asset2.merge(asset3))
            it.size()
        }

        assertThat(bytesWritten).isEqualTo(expectedFileSize)
    }

    private fun asset(name: String, vararg assetEntries: Pair<String, AssetEntryKind>): Asset {
        return Asset(
            name = name,
            fileTime = Instant.parse("2006-01-01T00:00:00Z"),
            assetEntries = assetEntries.map { (assetEntryName, kind) ->
                AssetEntry(name = assetEntryName, kind = kind, offset = 0u, size = 0u, dependencyNames = emptyList())
            }
        )
    }

    companion object {
        @JvmStatic
        fun assetEntriesNotBelongingToTheirAsset(): Stream<Arguments> {
            return Stream.of(
                Arguments.of("foo.w3d", "BAR", AssetEntryKind.HLOD),
                Arguments.of("foo.w3d", "BAR.BODY", AssetEntryKind.MESH),
                Arguments.of("foo.w3d", "FOO", AssetEntryKind.HIERARCHY),
                Arguments.of("foo.w3d", "H*BAR", AssetEntryKind.HIERARCHY),
                Arguments.of("foo.w3d", "A*FOO", AssetEntryKind.ANIMATION),
                Arguments.of("foo.w3d", "A*FOO_SKL.BAR", AssetEntryKind.ANIMATION),
                Arguments.of("foo.tga", "bar.tga", AssetEntryKind.TEXTURE),
                Arguments.of("foo.fx", "bar.fx", AssetEntryKind.FX_SHADER),
            )
        }
    }
}
