package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.core.domain.model.system.Platform
import zed.rainxch.core.domain.model.system.RuntimeFamily
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopRuntimeStatusRepositoryTest {
    private val logger =
        object : KomiStoreLogger {
            override fun debug(message: String) = Unit

            override fun info(message: String) = Unit

            override fun warn(message: String) = Unit

            override fun error(
                message: String,
                throwable: Throwable?,
            ) = Unit
        }

    @Test
    fun installedPackagesRevealTheRuntimeFamilies() =
        runBlocking {
            val packages = listOf(app("Java 21.0.1"), app("Python 3.12.4 (64-bit)"), app("Other"))
            val repository = DesktopRuntimeStatusRepository(Platform.WINDOWS, logger) { packages }
            assertEquals(setOf(RuntimeFamily.JAVA, RuntimeFamily.PYTHON), repository.installedRuntimes())
        }

    @Test
    fun aFailedScanStaysUnknown() =
        runBlocking {
            val repository = DesktopRuntimeStatusRepository(Platform.WINDOWS, logger) { throw IOException("query failed") }
            assertNull(repository.installedRuntimes())
        }

    @Test
    fun otherPlatformsAreNeverScanned() =
        runBlocking {
            var scans = 0
            val repository =
                DesktopRuntimeStatusRepository(Platform.LINUX, logger) {
                    scans++
                    emptyList()
                }
            assertNull(repository.installedRuntimes())
            assertEquals(0, scans)
        }

    private fun app(label: String) = WindowsInventory(label, label, "1.0", "vendor")
}
