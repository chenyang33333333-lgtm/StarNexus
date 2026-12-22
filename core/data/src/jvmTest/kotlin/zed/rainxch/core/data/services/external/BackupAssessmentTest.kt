package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.external.BackupAssessment.Status
import zed.rainxch.core.domain.model.system.SystemArchitecture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackupAssessmentTest {
    private val packageFile = UpdateBackup.Entry("app-x64.msi", 80, "sha256:" + "a".repeat(64))
    private val app = WindowsInventory("local", "Sample", "2.0", "Example")
    private val binding = mapOf("local" to "github:org/tool")
    private val clean = UpdateBackup.Report(emptyList(), emptyList(), emptyList())

    private fun assess(
        version: String = "1.0",
        files: List<UpdateBackup.Entry> = listOf(packageFile),
        report: UpdateBackup.Report = clean,
        bindings: Map<String, String> = binding,
        inventory: List<WindowsInventory> = listOf(app),
    ) = BackupAssessment.evaluate(
        UpdateBackup.Snapshot("github:Org/Tool", version, files),
        report, bindings, inventory, SystemArchitecture.X86_64,
    )

    @Test
    fun separatesCurrentOlderAndNewerPackages() {
        assertEquals(Status.SAME_VERSION, assess("v2.0").status)
        assertEquals(Status.OLDER_VERSION, assess().status)
        assertEquals(packageFile, assess().installer)
        assertEquals(Status.BACKUP_NEWER, assess("3.0").status)
        assertEquals(Status.UNKNOWN, assess("nightly").status)
    }

    @Test
    fun namesCannotSubstituteForIdentity() {
        assertEquals(Status.UNBOUND, assess(bindings = mapOf("local" to "codeberg:org/tool")).status)
        assertEquals(Status.MISSING, assess(inventory = listOf(app.copy(id = "other"))).status)
        assertEquals(Status.AMBIGUOUS, assess(bindings = binding + ("other" to "github:org/tool")).status)
    }

    @Test
    fun unsafeOrUnclearPackagesDoNotYieldCandidates() {
        assertEquals(Status.NO_PACKAGE, assess(files = listOf(packageFile.copy(name = "prefs.ini"))).status)
        assertEquals(Status.AMBIGUOUS, assess(files = listOf(packageFile, packageFile.copy(name = "app.exe"))).status)
        assertEquals(Status.INCOMPATIBLE, assess(files = listOf(packageFile.copy(name = "app-arm64.exe"))).status)
        assertNull(assess(files = listOf(packageFile.copy(bytes = 0))).installer)
    }

    @Test
    fun integrityFailureOverridesVersion() {
        val result = assess(report = clean.copy(changed = listOf(packageFile.name)))
        assertEquals(Status.DAMAGED, result.status)
        assertNull(result.installer)
    }
}
