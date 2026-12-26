package zed.rainxch.core.data.services.external

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.local.db.dao.FavoriteRepoDao
import zed.rainxch.core.data.local.db.entities.FavoriteRepoEntity
import zed.rainxch.core.data.services.external.DeviceTransfer.Favorite
import zed.rainxch.core.data.services.external.DeviceTransfer.Preferences
import zed.rainxch.core.data.services.external.DeviceTransfer.Snapshot
import zed.rainxch.core.domain.model.appearance.AppTheme
import zed.rainxch.core.domain.model.appearance.FontTheme
import zed.rainxch.core.domain.repository.TweaksRepository
import zed.rainxch.core.domain.utils.RepoIdCodec
import java.lang.reflect.Proxy
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceTransferTest {
    private val favorite = Favorite(42, "github:org/Tool")
    private val data = Snapshot(
        "工具 | github:org/Tool",
        mapOf("工具" to setOf("github:org/tool")),
        listOf(favorite),
        Preferences(AppTheme.NORD, FontTheme.SYSTEM, "zh-CN"),
    )

    private fun fixture(block: suspend (Path) -> Unit) = runBlocking {
        val root = Files.createTempDirectory("transfer-test")
        try {
            block(root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun roundTripDoesNotOverwriteOrIncludeLocalMetadata() = fixture { root ->
        val file = root.resolve("backup")
        val row = favorite.entity(1).copy(isInstalled = true, installedPackageName = "private", repoDescription = "secret")
        val safe = data.copy(favorites = listOf(requireNotNull(DeviceTransfer.favorite(row))))
        DeviceTransfer.write(file, safe)
        assertEquals(data, DeviceTransfer.read(file))
        assertFalse("secret" in Files.readString(file) || "private" in Files.readString(file))
        assertFailsWith<FileAlreadyExistsException> { DeviceTransfer.write(file, data) }
        assertFalse(favorite.entity(2).isInstalled)
    }

    @Test
    fun damagedAndUnsupportedFilesAreRejected() = fixture { root ->
        val file = root.resolve("backup")
        DeviceTransfer.write(file, data)
        val raw = Files.readString(file)
        for (value in listOf(raw + "x", raw.replace("Transfer/1", "Transfer/2"), raw.take(12))) {
            Files.writeString(file, value)
            assertFailsWith<IllegalArgumentException> { DeviceTransfer.read(file) }
        }
        assertFailsWith<IllegalArgumentException> { Favorite(42, "github:org/../other") }
        assertFailsWith<IllegalArgumentException> { Favorite(42, "codeberg:org/test") }
        assertFailsWith<IllegalArgumentException> { data.preferences!!.copy(language = "../file") }
    }

    @Test
    fun foreignHostAndEmptyLanguageRoundTrip() = fixture { root ->
        val other = Favorite(RepoIdCodec.encode("codeberg.org", 123), "codeberg:org/tool")
        assertEquals(other, DeviceTransfer.favorite(other.entity(0)))
        val snapshot = data.copy(favorites = listOf(other), preferences = data.preferences!!.copy(language = null))
        val file = root.resolve("sample")
        DeviceTransfer.write(file, snapshot)
        assertEquals(snapshot, DeviceTransfer.read(file))
    }

    @Test
    fun conflictingSourcesAndIdsStayLocal() {
        val incoming = data.copy(
            setup = "B | github:org/Tool | winget:Other.App",
            favorites = listOf(Favorite(42, "github:other/name"), Favorite(43, "github:org/tool")),
        )
        val preview = DeviceTransfer.preview(data, incoming)
        assertEquals(3, preview.conflicts.size)
        assertEquals(Snapshot(), preview.additions)
        assertEquals(Snapshot(), DeviceTransfer.preview(data, data).additions)
        assertEquals(3, DeviceTransfer.preview(data, data).duplicates)
    }

    @Test
    fun changedCategoryAndConflictingFavoriteMembershipAreNotMerged() {
        val incoming = data.copy(
            setup = "Other | github:org/Tool",
            favorites = listOf(Favorite(42, "github:org/renamed")),
            groups = mapOf("Other" to setOf("github:org/renamed")),
        )
        val delta = DeviceTransfer.preview(data, incoming)
        assertEquals(2, delta.conflicts.size)
        assertEquals(0, delta.duplicates)
        assertEquals(Snapshot(), delta.additions)
    }

    private inline fun <reified T> fake(crossinline call: (String, Any?) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            call(method.name, args?.firstOrNull())
        } as T

    @Test
    fun interruptedImportResumesAndStalePreviewsAreRejected() = fixture { root ->
        val records = mutableListOf<FavoriteRepoEntity>()
        val dao = fake<FavoriteRepoDao> { method, value ->
            when (method) {
                "getAllFavorites" -> flowOf(records.toList())
                "importNewFavorites" -> {
                    records.addAll((value as List<*>).filterIsInstance<FavoriteRepoEntity>())
                    Unit
                }
                else -> error(method)
            }
        }
        var language: String? = "en"
        val prefs = fake<TweaksRepository> { method, value ->
            when (method) {
                "getThemeColor" -> flowOf(AppTheme.NORD)
                "getFontTheme" -> flowOf(FontTheme.SYSTEM)
                "getAppLanguage" -> flowOf(language)
                "setAppLanguage" -> { language = value as String? }
                "setThemeColor", "setFontTheme" -> Unit
                else -> error(method)
            }
        }
        val store = DeviceTransferStore(dao, prefs, FavoriteCollections(root.resolve("groups")), root.resolve("setup").toFile())
        val file = root.resolve("transfer")
        DeviceTransfer.write(file, data)
        val preview = store.review(file)
        Files.copy(file, root.resolve("original"))
        val alternate = root.resolve("alternate")
        DeviceTransfer.write(alternate, data.copy(preferences = null))
        Files.write(file, Files.readAllBytes(alternate))
        assertFailsWith<ConcurrentModificationException> { store.apply(preview, false) }
        assertTrue(records.isEmpty())
        Files.write(file, Files.readAllBytes(root.resolve("original")))
        records.add(favorite.entity(1))
        assertFailsWith<ConcurrentModificationException> { store.apply(preview, false) }
        assertFalse(Files.exists(root.resolve("groups")))
        store.apply(store.review(file), false)
        assertEquals("en", language)
        store.apply(store.review(file), true)
        assertEquals(data, store.current().data)
        assertTrue(records.size == 1)
        assertEquals(Snapshot(), store.review(file).delta.additions)
    }
}
