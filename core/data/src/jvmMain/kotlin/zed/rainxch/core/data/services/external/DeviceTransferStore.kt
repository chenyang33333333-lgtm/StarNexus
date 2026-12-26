package zed.rainxch.core.data.services.external

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import zed.rainxch.core.data.local.db.dao.FavoriteRepoDao
import zed.rainxch.core.data.services.external.DeviceTransfer.Preferences
import zed.rainxch.core.data.services.external.DeviceTransfer.Snapshot
import zed.rainxch.core.domain.repository.TweaksRepository
import java.nio.file.Path
import java.util.ConcurrentModificationException

class DeviceTransferStore(
    private val dao: FavoriteRepoDao,
    private val tweaks: TweaksRepository,
    private val collections: FavoriteCollections = FavoriteCollections(),
    private val setupFile: java.io.File? = null,
) {
    data class State(val data: Snapshot, val ids: Set<Long>) {
        val excluded: Int get() = ids.size - data.favorites.size
    }

    data class Review(
        val path: Path,
        val local: State,
        val incoming: Snapshot,
        val delta: DeviceTransfer.Delta,
    )

    suspend fun current(includeBindings: Boolean = false): State {
        val records = dao.getAllFavorites().first()
        val list = when {
            setupFile == null -> SetupList.current()
            setupFile.exists() -> SetupList.read(setupFile)
            else -> SetupList.parse("")
        }
        val setup = if (includeBindings) list.merge(SetupList.fromBindings()) else list
        val data = Snapshot(
            setup.text,
            collections.read(),
            records.mapNotNull(DeviceTransfer::favorite).sortedBy { it.id },
            Preferences(tweaks.getThemeColor().first(), tweaks.getFontTheme().first(), tweaks.getAppLanguage().first()),
        )
        return State(data, records.mapTo(mutableSetOf()) { it.repoId })
    }

    suspend fun review(path: Path): Review {
        val incoming = DeviceTransfer.read(path)
        val local = current()
        return Review(path, local, incoming, DeviceTransfer.preview(local.data, incoming, local.ids))
    }

    suspend fun apply(review: Review, settings: Boolean) = lock.withLock {
        if (review != this@DeviceTransferStore.review(review.path)) throw ConcurrentModificationException()
        val old = review.local.data
        val changes = review.delta.additions
        val setup = SetupList.parse(old.setup).merge(SetupList.parse(changes.setup))
        val combined = old.groups.toMutableMap()
        changes.groups.forEach { (name, keys) -> combined[name] = combined[name].orEmpty() + keys }
        FavoriteCollections.encode(combined)
        // 各存储独立提交，重复导入时仅补齐未完成的部分。
        if (changes.favorites.isNotEmpty()) {
            val now = System.currentTimeMillis()
            dao.importNewFavorites(changes.favorites.map { it.entity(now) })
        }
        if (changes.groups.isNotEmpty()) collections.merge(old.groups, changes.groups)
        if (changes.setup.isNotBlank()) {
            if (setupFile == null) setup.save(old.setup) else setup.saveTo(setupFile, old.setup)
        }
        if (settings) changes.preferences?.let { prefs ->
            tweaks.setThemeColor(prefs.theme)
            tweaks.setFontTheme(prefs.font)
            tweaks.setAppLanguage(prefs.language)
        }
        val remaining = this@DeviceTransferStore.review(review.path).delta.additions
        check(remaining.favorites.isEmpty() && remaining.groups.isEmpty() && remaining.setup.isEmpty())
        check(!settings || remaining.preferences == null)
    }

    companion object {
        private val lock = Mutex()
    }
}
