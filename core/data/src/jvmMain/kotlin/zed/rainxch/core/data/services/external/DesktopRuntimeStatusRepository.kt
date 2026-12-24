package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zed.rainxch.core.domain.logging.KomiStoreLogger
import zed.rainxch.core.domain.model.system.Platform
import zed.rainxch.core.domain.model.system.RuntimeFamily
import zed.rainxch.core.domain.repository.RuntimeStatusRepository
import java.io.IOException

class DesktopRuntimeStatusRepository(
    private val platform: Platform,
    private val logger: KomiStoreLogger,
    private val scan: () -> List<WindowsInventory> = WindowsInventory::scan,
) : RuntimeStatusRepository {
    override suspend fun installedRuntimes(): Set<RuntimeFamily>? =
        withContext(Dispatchers.IO) {
            if (platform != Platform.WINDOWS) {
                null
            } else {
                scanOrUnknown()
            }
        }

    private fun scanOrUnknown(): Set<RuntimeFamily>? =
        try {
            RuntimeInventory
                .classify(scan())
                .filterValues { it.isNotEmpty() }
                .keys
                .mapTo(mutableSetOf()) { it.domain }
        } catch (e: IOException) {
            logger.warn("Runtime inventory unavailable (${e::class.simpleName})")
            null
        }
}
