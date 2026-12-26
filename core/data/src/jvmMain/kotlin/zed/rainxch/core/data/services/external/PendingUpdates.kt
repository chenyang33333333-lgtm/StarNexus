package zed.rainxch.core.data.services.external

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import zed.rainxch.core.data.local.DesktopAppDataPaths
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.util.UUID

class PendingUpdates internal constructor(private val file: File) {
    constructor() : this(File(DesktopAppDataPaths.appDataDir(), "pending-updates-v1.json"))

    @Serializable
    @ConsistentCopyVisibility
    data class Task internal constructor(
        val token: String,
        val source: String,
        val oldId: String,
        val label: String,
        val version: String,
        val code: String,
        val publisher: String? = null,
    ) {
        internal fun validate() {
            require(UUID.fromString(token).toString() == token)
            val provider = requireNotNull(WindowsSource.parse(source)).provider
            require(Regex("[0-9a-f]{64}").matches(oldId))
            require(label.isNotBlank() && label.length <= MAX_TEXT_LENGTH && label.none { it.isISOControl() || it.category == CharCategory.FORMAT })
            require(Regex("[vV]?[0-9]{1,9}(?:[.][0-9]{1,9}){1,3}").matches(version))
            if (provider == "winget") {
                require(code.isEmpty() && publisher != null && publisher.length <= MAX_TEXT_LENGTH)
                require(publisher.none { it.isISOControl() || it.category == CharCategory.FORMAT })
            } else {
                require(provider == "github" && publisher == null && BackupProduct.guid(code) == code)
            }
        }

        internal fun match(
            bindings: Map<String, String>,
            inventory: List<WindowsInventory>,
            catalogVersion: String? = null,
        ): WindowsInventory? {
            validate()
            val bound = bindings.filterValues { it.equals(source, true) }.keys.singleOrNull() == oldId
            val found = if (!bound) null else if (publisher != null) catalogMatch(inventory, catalogVersion) else productMatch(bindings, inventory)
            return found
        }

        private fun catalogMatch(
            inventory: List<WindowsInventory>,
            catalogVersion: String?,
        ): WindowsInventory? {
            if (catalogVersion != version) return null
            return inventory.singleOrNull { it.id == oldId }?.takeIf {
                it.version == version && it.publisher == publisher && it.label == label
            }
        }

        private fun productMatch(
            bindings: Map<String, String>,
            inventory: List<WindowsInventory>,
        ): WindowsInventory? {
            val old = WindowsInventory(oldId, label, "", "")
            val product = BackupProduct(BackupProduct.Status.CONSISTENT, label, version, code)
            val outcome = ManagedInstall.finish(0, old, product) { inventory }
            val settled =
                outcome == ManagedInstall.Outcome.INSTALLED || outcome == ManagedInstall.Outcome.REBIND
            val found = inventory.single { it.msiCode == code }
            val unclaimed = found.id == oldId || !bindings.containsKey(found.id)
            return found.takeIf { settled && unclaimed }
        }
    }

    companion object {
        private val lock = Any()
        private val active = mutableSetOf<String>()
        private const val MAX_TEXT_LENGTH = 256
        private const val MAX_FILE_BYTES = 1048576L
        private const val MAX_TASKS = 200
    }

    private fun read(): List<Task> {
        if (Files.notExists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return emptyList()
        require(Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) && file.length() in 1..MAX_FILE_BYTES)
        val tasks = Json.decodeFromString<List<Task>>(Files.readString(file.toPath()))
        require(tasks.size <= MAX_TASKS && tasks.distinctBy { it.oldId }.size == tasks.size)
        require(tasks.distinctBy { it.token }.size == tasks.size)
        tasks.forEach { it.validate() }
        return tasks
    }

    private fun write(tasks: List<Task>) {
        require(tasks.size <= MAX_TASKS)
        val tmp = File.createTempFile("pending-", ".tmp", file.parentFile)
        try {
            tmp.writeText(Json.encodeToString(tasks))
            require(PendingUpdates(tmp).read() == tasks)
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
    }

    fun list(): List<Task> = synchronized(lock) { read().filterNot { it.token in active } }

    internal fun start(row: WindowsUpdates.Result, code: String, setup: SetupList? = null): Task = synchronized(lock) {
        val local = requireNotNull(row.local)
        val publisher = if (row.source.provider == "winget") local.publisher else null
        val task = Task(UUID.randomUUID().toString(), row.source.key, local.id, local.label, row.check.version, code, publisher)
        task.validate()
        val tasks = read()
        require(tasks.none { it.oldId == local.id || it.source.equals(task.source, true) })
        if (setup != null) require(tasks.none { setup.identityOf(it.source) == setup.identityOf(task.source) })
        write(tasks + task)
        active.add(task.token)
        task
    }

    internal fun end(task: Task, outcome: ManagedInstall.Outcome?) = synchronized(lock) {
        active.remove(task.token)
        if (outcome in setOf(ManagedInstall.Outcome.INSTALLED, ManagedInstall.Outcome.USER_EXIT, ManagedInstall.Outcome.BUSY)) {
            dismiss(task)
        }
    }

    fun dismiss(task: Task) = synchronized(lock) {
        val tasks = read()
        require(task in tasks && task.token !in active)
        write(tasks - task)
    }

    fun preview(task: Task): WindowsInventory? {
        require(task in list())
        val source = requireNotNull(WindowsSource.parse(task.source))
        val bindings = WindowsInventory.bindings()
        val conflicted = SetupCheck.conflicts(SetupList.current().rowFor(source), bindings)
        return if (conflicted) null else task.match(bindings, WindowsInventory.scan(), catalogVersion(source))
    }

    private fun catalogVersion(source: WindowsSource): String? {
        if (source.provider != "winget") return null
        return try {
            val output = source.readWinGet(listOf("list") + source.arguments().drop(1))
            WinGetReview.installedVersion(source.identifier, output)
        } catch (_: java.io.IOException) {
            null
        }
    }

    internal fun finishUpgrade(task: Task, verified: Boolean) = synchronized(lock) {
        require(task.publisher != null)
        active.remove(task.token)
        if (verified) dismiss(task)
    }

    fun confirm(task: Task, reviewed: WindowsInventory) =
        confirmWith(task, reviewed, WindowsInventory.bindings(), WindowsInventory.scan(), WindowsInventory.Companion::saveBindings)

    internal fun confirmWith(
        task: Task,
        reviewed: WindowsInventory,
        bindings: Map<String, String>,
        inventory: List<WindowsInventory>,
        save: (List<WindowsInventory>, Map<String, String>, Map<String, String>) -> Unit,
    ) {
        synchronized(lock) {
            require(task in list() && task.match(bindings, inventory) == reviewed)
            if (reviewed.id != task.oldId) {
                val old = WindowsInventory(task.oldId, task.label, "", "")
                save(listOf(old, reviewed), mapOf(reviewed.id to task.source), bindings)
            }
            dismiss(task)
        }
    }
}
