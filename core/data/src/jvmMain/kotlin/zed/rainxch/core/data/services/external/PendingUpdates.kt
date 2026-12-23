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
            require(label.isNotBlank() && label.length <= 256 && label.none { it.isISOControl() || it.category == CharCategory.FORMAT })
            require(Regex("[vV]?[0-9]{1,9}(?:[.][0-9]{1,9}){1,3}").matches(version))
            if (provider == "winget") {
                require(code.isEmpty() && publisher != null && publisher.length <= 256)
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
            if (bindings.filterValues { it.equals(source, true) }.keys.singleOrNull() != oldId) return null
            if (publisher != null) {
                if (catalogVersion != version) return null
                return inventory.singleOrNull { it.id == oldId }?.takeIf {
                    it.version == version && it.publisher == publisher && it.label == label
                }
            }
            val old = WindowsInventory(oldId, label, "", "")
            val product = BackupProduct(BackupProduct.Status.CONSISTENT, label, version, code)
            val outcome = ManagedInstall.finish(0, old, product) { inventory }
            if (outcome != ManagedInstall.Outcome.INSTALLED && outcome != ManagedInstall.Outcome.REBIND) return null
            val found = inventory.single { it.msiCode == code }
            if (found.id != oldId && bindings.containsKey(found.id)) return null
            return found
        }
    }

    companion object {
        private val lock = Any()
        private val active = mutableSetOf<String>()
    }

    private fun read(): List<Task> {
        if (Files.notExists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return emptyList()
        require(Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS) && file.length() in 1..1048576L)
        val tasks = Json.decodeFromString<List<Task>>(Files.readString(file.toPath()))
        require(tasks.size <= 200 && tasks.distinctBy { it.oldId }.size == tasks.size)
        require(tasks.distinctBy { it.token }.size == tasks.size)
        tasks.forEach { it.validate() }
        return tasks
    }

    private fun write(tasks: List<Task>) {
        require(tasks.size <= 200)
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
        val version = if (source.provider == "winget") {
            try {
                val output = source.readWinGet(listOf("list") + source.arguments().drop(1))
                WinGetReview.installedVersion(source.identifier, output) ?: return null
            } catch (_: java.io.IOException) {
                return null
            }
        } else null
        val bindings = WindowsInventory.bindings()
        if (SetupCheck.conflicts(SetupList.current().rowFor(source), bindings)) return null
        return task.match(bindings, WindowsInventory.scan(), version)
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
