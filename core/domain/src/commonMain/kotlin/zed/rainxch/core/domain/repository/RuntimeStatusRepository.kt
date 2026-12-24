package zed.rainxch.core.domain.repository

import zed.rainxch.core.domain.model.system.RuntimeFamily

// Returns null when the installed runtimes cannot be determined on this device.
interface RuntimeStatusRepository {
    suspend fun installedRuntimes(): Set<RuntimeFamily>?
}
