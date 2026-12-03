package de.darkatra.bfme2.big

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.EOFException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.deleteIfExists
import kotlin.io.path.outputStream
import kotlin.io.path.readBytes

internal class BigArchiveTest {

    private val helloFile by lazy { javaClass.getResource("/test/hello.txt")!! }
    private val worldFile by lazy { javaClass.getResource("/test/world.txt")!! }
    private val testArchive by lazy { javaClass.getResource("/test/multiple-files.big")!! }

    @Test
    internal fun `should write big archive with files to disk`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("out.big")
        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempFile)

        val entry = bigArchive.createEntry("/test/hello.txt")

        assertThat(bigArchive.entries).hasSize(1)
        assertThat(bigArchive.entries[0]).isNotNull
        assertThat(bigArchive.entries[0].name).isEqualTo("/test/hello.txt")
        assertThat(bigArchive.entries[0].archive).isEqualTo(bigArchive)
        assertThat(bigArchive.entries[0].offset).isEqualTo(0u)
        assertThat(bigArchive.entries[0].size).isEqualTo(0u)
        assertThat(bigArchive.entries[0].hasPendingChanges).isTrue
        assertThat(bigArchive.entries[0].pendingOutputStream).isNotNull

        // write to the entry
        helloFile.openStream().buffered().use { input ->
            entry.outputStream().buffered().use { output ->
                input.transferTo(output)
            }
        }
        bigArchive.writeToDisk()

        assertThatExpectedEntryForTestFileExists(bigArchive)

        // write to the entry again (should override and produce the same result)
        helloFile.openStream().buffered().use { input ->
            entry.outputStream().buffered().use { output ->
                input.transferTo(output)
            }
        }
        bigArchive.writeToDisk()

        assertThatExpectedEntryForTestFileExists(bigArchive)
    }

    @Test
    internal fun `should fail to create the same big archive entry twice`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("out.big")
        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempFile)

        bigArchive.createEntry("/test/hello.txt")

        assertThrows<IllegalStateException> {
            bigArchive.createEntry("/test/hello.txt")
        }
    }

    @Test
    internal fun `should fail to get big archive entry if it does not exist`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("out.big")
        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempFile)

        assertThat(bigArchive.getEntry("/test/hello.txt")).isNull()
    }

    @Test
    internal fun `should get big archive entry`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("out.big")
        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempFile)

        bigArchive.createEntry("/test/hello.txt")

        assertThat(bigArchive.getEntry("/test/hello.txt")).isNotNull()
    }

    @Test
    internal fun `should read big archive with files`() {

        val tempFile = Files.createTempFile("archive", ".big").also { it.deleteIfExists() }
        testArchive.openStream().buffered().use { input ->
            tempFile.outputStream().buffered().use { output ->
                input.transferTo(output)
            }
        }

        val bigArchive = BigArchive.from(tempFile)

        assertThat(bigArchive.entries).hasSize(2)
        assertThat(bigArchive.entries[0]).isNotNull
        assertThat(bigArchive.entries[0].name).isEqualTo("/test/hello.txt")
        assertThat(bigArchive.entries[0].archive).isEqualTo(bigArchive)
        assertThat(bigArchive.entries[0].offset).isEqualTo(72u)
        assertThat(bigArchive.entries[0].size).isEqualTo(592u)
        assertThat(bigArchive.entries[0].hasPendingChanges).isFalse
        assertThat(bigArchive.entries[0].pendingOutputStream).isNotNull

        val firstFileBytes = bigArchive.entries[0].inputStream().use { it.readAllBytes() }
        assertThat(firstFileBytes).isEqualTo(helloFile.openStream().buffered().use { it.readAllBytes() })

        assertThat(bigArchive.entries[1]).isNotNull
        assertThat(bigArchive.entries[1].name).isEqualTo("/test/world.txt")
        assertThat(bigArchive.entries[1].archive).isEqualTo(bigArchive)
        assertThat(bigArchive.entries[1].offset).isEqualTo(664u)
        assertThat(bigArchive.entries[1].size).isEqualTo(17u)
        assertThat(bigArchive.entries[1].hasPendingChanges).isFalse
        assertThat(bigArchive.entries[1].pendingOutputStream).isNotNull

        val secondFileBytes = bigArchive.entries[1].inputStream().use { it.readAllBytes() }
        assertThat(secondFileBytes).isEqualTo(worldFile.openStream().buffered().use { it.readAllBytes() })
    }

    @Test
    internal fun `should fail to read a truncated big archive`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("truncated.big")
        Files.write(tempFile, testArchive.openStream().use { it.readNBytes(20) })

        assertThrows<EOFException> {
            BigArchive.from(tempFile)
        }
    }

    @Test
    internal fun `should fail to read a big archive entry that ends before its size`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        val archiveBytes = testArchive.openStream().use { it.readAllBytes() }
        Files.write(tempFile, archiveBytes)

        val bigArchive = BigArchive.from(tempFile)
        val lastEntry = bigArchive.entries.maxBy(BigArchiveEntry::offset)
        Files.write(tempFile, archiveBytes.copyOf(archiveBytes.size - 1))

        assertThrows<EOFException> {
            lastEntry.inputStream().use { it.readAllBytes() }
        }
    }

    @Test
    internal fun `should not overwrite a big archive if one of its entries ends before its size`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        val archiveBytes = testArchive.openStream().use { it.readAllBytes() }
        Files.write(tempFile, archiveBytes)

        val bigArchive = BigArchive.from(tempFile)
        val truncatedBytes = archiveBytes.copyOf(archiveBytes.size - 1)
        Files.write(tempFile, truncatedBytes)

        assertThrows<EOFException> {
            bigArchive.writeToDisk()
        }
        assertThat(tempFile.readBytes()).isEqualTo(truncatedBytes)
    }

    @Test
    internal fun `should keep existing entries when adding an entry to a big archive read from disk`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        testArchive.openStream().buffered().use { input -> Files.copy(input, tempFile) }

        val bigArchive = BigArchive.from(tempFile)
        bigArchive.createEntry("/test/new.txt").outputStream().use { output ->
            output.write("new".toByteArray())
        }
        bigArchive.writeToDisk()

        val reloadedArchive = BigArchive.from(tempFile)

        assertThat(reloadedArchive.entries.map(BigArchiveEntry::name)).containsExactly("/test/hello.txt", "/test/new.txt", "/test/world.txt")
        assertThat(reloadedArchive.getEntry("/test/hello.txt")!!.inputStream().use { it.readAllBytes() })
            .isEqualTo(helloFile.openStream().buffered().use { it.readAllBytes() })
        assertThat(reloadedArchive.getEntry("/test/new.txt")!!.inputStream().use { it.readAllBytes() })
            .isEqualTo("new".toByteArray())
        assertThat(reloadedArchive.getEntry("/test/world.txt")!!.inputStream().use { it.readAllBytes() })
            .isEqualTo(worldFile.openStream().buffered().use { it.readAllBytes() })
    }

    @Test
    internal fun `should keep remaining entries when deleting an entry from a big archive read from disk`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        testArchive.openStream().buffered().use { input -> Files.copy(input, tempFile) }

        BigArchive.from(tempFile).deleteEntry("/test/world.txt")

        val reloadedArchive = BigArchive.from(tempFile)

        assertThat(reloadedArchive.entries.map(BigArchiveEntry::name)).containsExactly("/test/hello.txt")
        assertThat(reloadedArchive.getEntry("/test/hello.txt")!!.inputStream().use { it.readAllBytes() })
            .isEqualTo(helloFile.openStream().buffered().use { it.readAllBytes() })
    }

    @Test
    internal fun `should not duplicate entries when reading a big archive from disk again`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        testArchive.openStream().buffered().use { input -> Files.copy(input, tempFile) }

        val bigArchive = BigArchive.from(tempFile)
        bigArchive.readFromDisk()

        assertThat(bigArchive.entries.map(BigArchiveEntry::name)).containsExactly("/test/hello.txt", "/test/world.txt")
    }

    @Test
    internal fun `should write content of a new big archive entry that was not flushed`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        testArchive.openStream().buffered().use { input -> Files.copy(input, tempFile) }

        val bigArchive = BigArchive.from(tempFile)
        bigArchive.createEntry("/test/new.txt").outputStream().write("new".toByteArray())
        bigArchive.writeToDisk()

        assertThatEntriesHaveContent(
            BigArchive.from(tempFile),
            "/test/hello.txt" to helloFile.openStream().buffered().use { it.readAllBytes() },
            "/test/new.txt" to "new".toByteArray(),
            "/test/world.txt" to worldFile.openStream().buffered().use { it.readAllBytes() }
        )
    }

    @Test
    internal fun `should write content of an existing big archive entry that was not flushed`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        testArchive.openStream().buffered().use { input -> Files.copy(input, tempFile) }

        val bigArchive = BigArchive.from(tempFile)
        bigArchive.getEntry("/test/hello.txt")!!.outputStream().write("changed".toByteArray())
        bigArchive.writeToDisk()

        assertThatEntriesHaveContent(
            BigArchive.from(tempFile),
            "/test/hello.txt" to "changed".toByteArray(),
            "/test/world.txt" to worldFile.openStream().buffered().use { it.readAllBytes() }
        )
    }

    @Test
    internal fun `should replace big archive entry content when obtaining another output stream`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("multiple-files.big")
        testArchive.openStream().buffered().use { input -> Files.copy(input, tempFile) }

        val bigArchive = BigArchive.from(tempFile)
        val entry = bigArchive.getEntry("/test/hello.txt")!!
        entry.outputStream().use { it.write("first".toByteArray()) }
        entry.outputStream().use { it.write("second".toByteArray()) }

        assertThat(entry.inputStream().use { it.readAllBytes() }).isEqualTo("second".toByteArray())

        bigArchive.writeToDisk()

        assertThatEntriesHaveContent(
            BigArchive.from(tempFile),
            "/test/hello.txt" to "second".toByteArray(),
            "/test/world.txt" to worldFile.openStream().buffered().use { it.readAllBytes() }
        )
    }

    @Test
    internal fun `should write and read big archive entry names with non-ascii characters as ISO-8859-1`(@TempDir tempDir: Path) {

        val entryName = "/test/h\u00e9llo.txt"
        val tempFile = tempDir.resolve("out.big")
        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempFile)

        helloFile.openStream().buffered().use { input ->
            bigArchive.createEntry(entryName).outputStream().buffered().use { output ->
                input.transferTo(output)
            }
        }
        bigArchive.writeToDisk()

        assertThat(tempFile.readBytes()).containsSequence(*(entryName.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0)))

        val reloadedArchive = BigArchive.from(tempFile)

        assertThat(reloadedArchive.entries.map(BigArchiveEntry::name)).containsExactly(entryName)
        assertThat(reloadedArchive.getEntry(entryName)!!.inputStream().use { it.readAllBytes() })
            .isEqualTo(helloFile.openStream().buffered().use { it.readAllBytes() })
    }

    @Test
    internal fun `should fail to create big archive entry with characters not representable in ISO-8859-1`(@TempDir tempDir: Path) {

        val tempFile = tempDir.resolve("out.big")
        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempFile)

        assertThrows<IllegalArgumentException> {
            bigArchive.createEntry("/test/\u65e5.txt")
        }
    }

    @Test
    internal fun `should create big archive entry with a name of up to 259 characters`(@TempDir tempDir: Path) {

        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempDir.resolve("out.big"))

        assertThat(bigArchive.createEntry("a".repeat(259)).name).hasSize(259)
    }

    @Test
    internal fun `should fail to create big archive entry with a name longer than 259 characters`(@TempDir tempDir: Path) {

        val bigArchive = BigArchive(BigArchiveVersion.BIG_F, tempDir.resolve("out.big"))

        assertThrows<IllegalArgumentException> {
            bigArchive.createEntry("a".repeat(260))
        }
    }

    private fun assertThatEntriesHaveContent(bigArchive: BigArchive, vararg expectedEntries: Pair<String, ByteArray>) {
        assertThat(bigArchive.entries.map(BigArchiveEntry::name)).containsExactly(*expectedEntries.map { it.first }.toTypedArray())
        expectedEntries.forEach { (name, content) ->
            assertThat(bigArchive.getEntry(name)!!.inputStream().use { it.readAllBytes() }).`as`(name).isEqualTo(content)
        }
    }

    private fun assertThatExpectedEntryForTestFileExists(bigArchive: BigArchive) {
        assertThat(bigArchive.entries).hasSize(1)
        assertThat(bigArchive.entries[0]).isNotNull
        assertThat(bigArchive.entries[0].name).isEqualTo("/test/hello.txt")
        assertThat(bigArchive.entries[0].archive).isEqualTo(bigArchive)
        assertThat(bigArchive.entries[0].offset).isEqualTo(40u)
        assertThat(bigArchive.entries[0].size).isEqualTo(592u)
        assertThat(bigArchive.entries[0].hasPendingChanges).isFalse
        assertThat(bigArchive.entries[0].pendingOutputStream).isNotNull
    }
}
