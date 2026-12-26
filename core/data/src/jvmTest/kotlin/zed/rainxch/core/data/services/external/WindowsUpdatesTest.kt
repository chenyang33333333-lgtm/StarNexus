package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowsUpdatesTest {
    @Test
    fun installPathsAndRelatedVersions() {
        val folder = "D:\\Apps\\Editor"
        val item = WindowsInventory.parse(listOf("key\tEditor 1.0\t1.0\tTest\t0\t$folder")).single()
        assertEquals(folder, item.directory)
        assertTrue(InstallReview.matches(folder, listOf("d:\\apps\\editor\\main.exe")))
        assertFalse(InstallReview.matches(folder, listOf("D:\\Apps\\Editor2\\main.exe")))
        assertEquals(null, InstallReview.directory("D:\\Apps\\..\\Windows"))
        assertEquals(null, InstallReview.directory("\\\\host\\share"))
        assertEquals(setOf(item.id, "b"), InstallReview.related(listOf(item, item.copy(id = "b", label = "Editor 2.0"))))
    }

    @Test
    fun lockSurvivesReleaseChangeAndRequiresExplicitUnlock() = runBlocking {
        val dir = createTempDirectory().toFile()
        try {
            val file = dir.resolve("versions")
            suspend fun check(version: String) = WindowsUpdates.check(sources, bindings, apps) {
                SetupCheck(SetupCheck.State.INSTALLER, version)
            }
            val locked = WindowsUpdates.save(file, check("2.0"), true, emptyMap(), bindings, lock = true)
            val later = check("3.0")
            assertTrue(later.all { it.skipped(WindowsUpdates.read(file)) })
            assertFailsWith<IllegalArgumentException> { WindowsUpdates.save(file, later, false, locked, bindings) }
            assertTrue(WindowsUpdates.save(file, later, false, locked, bindings, lock = true).isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    private val sources = listOf("github:abc/editor", "codeberg:abc/editor").map { requireNotNull(WindowsSource.parse(it)) }
    private val apps = listOf("a", "b").map { WindowsInventory(it.repeat(64), "Editor", "1.0", "Test") }
    private val bindings = apps.zip(sources).associate { it.first.id to it.second.key }

    @Test
    fun linkedSourcesBlockDuplicateOwnersBeforeAnyQuery() = runBlocking {
        val setup = SetupList.parse("Editor | GitHub:ABC/Editor | codeberg:abc/editor")
        val rows = WindowsUpdates.checkWithCatalog(sources, bindings, apps, null, setup) { error("unexpected") }
        assertTrue(rows.all { it.check.state == SetupCheck.State.CONFLICT && !it.canSkip })
        val single = bindings.filterKeys { it == apps.last().id }
        val result = WindowsUpdates.checkWithCatalog(sources.takeLast(1), single, apps, null, setup) {
            SetupCheck(SetupCheck.State.INSTALLER, "2.0")
        }.single()
        assertTrue(result.canSkip)
        assertEquals(sources.last().key, result.source.key)
    }

    @Test
    fun refusesConflictingBindingAndStaleSkipWithoutWriting() = runBlocking {
        val setup = SetupList.parse("Editor | github:abc/editor | codeberg:abc/editor")
        val dir = createTempDirectory().toFile()
        try {
            val target = dir.resolve("bindings.tsv")
            assertFailsWith<IllegalArgumentException> {
                WindowsInventory.saveTo(target, apps, bindings.keys, bindings, setup = setup)
            }
            assertFalse(target.exists())
            val rows = WindowsUpdates.check(sources, bindings, apps) { SetupCheck(SetupCheck.State.INSTALLER, "2.0") }
            assertFailsWith<IllegalArgumentException> {
                WindowsUpdates.save(target, rows, true, emptyMap(), bindings, setup)
            }
            assertFalse(target.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun batchSkipSurvivesReadAndIsScopedToVersionAndSource() = runBlocking {
        val dir = createTempDirectory().toFile()
        val target = dir.resolve("test.tsv")
        try {
            val rows = WindowsUpdates.check(sources, bindings, apps) { SetupCheck(SetupCheck.State.INSTALLER, "v2.0") }
            assertTrue(rows.all { it.canSkip })
            WindowsUpdates.save(target, rows, true, emptyMap(), bindings)
            val saved = WindowsUpdates.read(target)
            assertTrue(rows.all { it.skipped(saved) })
            assertFalse(rows.first().copy(source = requireNotNull(WindowsSource.parse("github:abc/new"))).skipped(saved))
            assertFalse(rows.first().copy(check = SetupCheck(SetupCheck.State.INSTALLER, "v2.1")).skipped(saved))
            val rest = WindowsUpdates.save(target, rows.take(1), false, saved, bindings)
            assertFalse(rows.first().skipped(rest))
            assertTrue(rows.last().skipped(rest))
            assertFailsWith<IllegalArgumentException> { WindowsUpdates.save(target, rows, false, saved, bindings) }
            assertFailsWith<IllegalArgumentException> { WindowsUpdates.save(target, rows.take(1), true, rest, emptyMap()) }
            assertEquals(rest, WindowsUpdates.read(target))
            WindowsUpdates.save(target, rows.takeLast(1), false, rest, bindings)
            assertTrue(WindowsUpdates.read(target).isEmpty())
        } finally {
            target.delete()
            dir.delete()
        }
    }

    @Test
    fun missingOrAmbiguousBindingsAreNeverQueried() = runBlocking {
        val conflict = bindings + ("other" to sources.first().key)
        val rows = WindowsUpdates.check(sources, conflict, apps.take(1)) { error("unexpected") }
        assertEquals(SetupCheck.State.CONFLICT, rows.first().check.state)
        assertEquals(BoundVersion.MISSING, rows.last().comparison)
        assertTrue(rows.none { it.canSkip })
        assertFailsWith<IllegalArgumentException> {
            WindowsUpdates.check(sources + sources, bindings, apps) { error("unexpected") }
        }
        Unit
    }

    @Test
    fun scoopMainVersionIsReadOnlyAndOtherBucketsAreNotQueried() = runBlocking {
        val selected = listOf("main", "other").map { requireNotNull(WindowsSource.parse("scoop:$it/editor")) }
        val bound = apps.zip(selected).associate { it.first.id to it.second.key }
        val results = WindowsUpdates.check(selected, bound, apps) {
            assertEquals("main/editor", it.identifier)
            SetupCheck(SetupCheck.State.CATALOG, "2.0")
        }
        assertTrue(results.first().canSkip)
        assertFalse(ManagedDownload.supported(results.first()))
        assertEquals(SetupCheck.State.UNSUPPORTED, results.last().check.state)
    }

    @Test
    fun gitLabTagsCanBeIgnoredButNeverQueuedAsInstallers() = runBlocking {
        val source = requireNotNull(WindowsSource.parse("gitlab:group/sub/editor"))
        val bound = mapOf(apps.first().id to source.key)
        suspend fun check(tag: String) = WindowsUpdates.check(listOf(source), bound, apps) {
            SetupCheck(SetupCheck.State.RELEASE_LINKS, tag)
        }.single()
        val update = check("v2.0")
        assertTrue(update.canSkip)
        assertFalse(ManagedDownload.supported(update))
        val skipped = mapOf(update.key to "v2.0")
        assertTrue(update.skipped(skipped))
        assertFalse(check("v2.1").skipped(skipped))
        assertFalse(check("v3.0-rc1").canSkip)
        assertFalse(check("").canSkip)
    }

    @Test
    fun catalogChecksRequireExactLocalAgreement() = runBlocking {
        val source = requireNotNull(WindowsSource.parse("winget:Vendor.Editor"))
        val bound = mapOf(apps.first().id to source.key)
        val report = WinGetReview.Report(source.identifier, "2.0", "details", "1.0")
        suspend fun check(candidate: WinGetReview.Report) =
            WindowsUpdates.checkWithCatalog(listOf(source), bound, apps, { candidate }) { error("unexpected") }.single()
        val update = check(report)
        assertTrue(update.canSkip)
        assertFalse(ManagedDownload.supported(update))
        assertEquals(BoundVersion.CURRENT, check(report.copy(version = "1.0")).comparison)
        assertEquals(BoundVersion.NEWER_LOCAL, check(report.copy(version = "0.9")).comparison)
        for (bad in listOf(report.copy(installed = null), report.copy(installed = "1.1"), report.copy(id = "Other.Id"))) {
            assertFalse(check(bad).canSkip)
        }
        assertEquals(SetupCheck.State.UNSUPPORTED, WindowsUpdates.check(listOf(source), bound, apps) { error("unexpected") }.single().check.state)
    }

    @Test
    fun catalogFailureDoesNotBlockOtherProviders() = runBlocking {
        val source = requireNotNull(WindowsSource.parse("winget:Vendor.Editor"))
        val bound = bindings + (apps.last().id to source.key)
        val results = WindowsUpdates.checkWithCatalog(listOf(source, sources.first()), bound, apps, { error("offline") }) {
            SetupCheck(SetupCheck.State.INSTALLER, "2.0")
        }
        assertEquals(SetupCheck.State.FAILED, results.first().check.state)
        assertTrue(results.last().canSkip)
    }

    @Test
    fun failureDoesNotHideOtherResults() = runBlocking {
        val rows = WindowsUpdates.check(sources, bindings, apps) {
            if (it.provider == "github") SetupCheck(SetupCheck.State.FAILED) else SetupCheck(SetupCheck.State.PORTABLE, "2.0")
        }
        assertFalse(rows.first().canSkip)
        assertTrue(rows.last().canSkip)
        for (version in listOf("1.0", "0.9", "v2-beta")) {
            val current = WindowsUpdates.check(sources, bindings, apps) { SetupCheck(SetupCheck.State.INSTALLER, version) }
            assertTrue(current.none { it.canSkip })
        }
        val missing = WindowsUpdates.check(sources, bindings, apps) { SetupCheck(SetupCheck.State.NO_MATCH, "2.0") }
        assertTrue(missing.none { it.canSkip })
    }
}
