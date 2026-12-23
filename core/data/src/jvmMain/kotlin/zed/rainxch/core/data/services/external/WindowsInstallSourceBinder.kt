package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zed.rainxch.core.domain.system.InstallSourceBinder
import java.io.IOException

class WindowsInstallSourceBinder : InstallSourceBinder {
    override suspend fun bindInstalled(
        sourceHost: String?,
        owner: String,
        name: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val source = sourceFor(sourceHost, owner, name) ?: return@withContext false
            val target = match(WindowsInventory.scan(), name) ?: return@withContext false
            try {
                WindowsInventory.bind(target.id, source)
                true
            } catch (_: WindowsInventory.BindingConflict) {
                false
            } catch (_: IOException) {
                false
            }
        }

    companion object {
        fun sourceFor(
            host: String?,
            owner: String,
            name: String,
        ): WindowsSource? {
            val normalized = host?.trim()?.lowercase()
            val key =
                when (normalized) {
                    null, "", "github.com" -> "github:$owner/$name"
                    "codeberg.org" -> "codeberg:$owner/$name"
                    "gitlab.com" -> "gitlab:$owner/$name"
                    else -> "forgejo:$normalized/$owner/$name"
                }
            return WindowsSource.parse(key)
        }

        fun match(
            apps: List<WindowsInventory>,
            name: String,
        ): WindowsInventory? {
            val wanted = normalize(name)
            if (wanted.isEmpty()) return null
            return apps.filter { normalize(it.label) == wanted }.singleOrNull()
        }

        private fun normalize(value: String): String = value.filter { it.isLetterOrDigit() }.lowercase()
    }
}
