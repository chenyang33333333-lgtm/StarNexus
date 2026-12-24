package zed.rainxch.core.data.services.external

import zed.rainxch.core.domain.model.system.RuntimeFamily
import zed.rainxch.core.domain.repository.RuntimeStatusRepository

// Desktop runtimes cannot be inferred from the installed packages on Android.
object AndroidRuntimeStatusRepository : RuntimeStatusRepository {
    override suspend fun installedRuntimes(): Set<RuntimeFamily>? = null
}
