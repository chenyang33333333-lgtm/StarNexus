package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.external.BackupProduct.Status
import zed.rainxch.core.data.services.windowsQuery
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class BackupProductTest {
    private val current = "{12345678-ABCD-1234-5678-123456789ABC}"
    private val previous = "{12345678-ABCD-1234-5678-123456789ABD}"
    private val family = "{12345678-ABCD-1234-5678-123456789ABE}"

    @Test
    fun requiresInstallerMarkerAndValidCode() {
        fun inventory(code: String, flag: String) =
            WindowsInventory.parse(listOf("key\\$code\tExample\t2.0\tTest\t$flag")).single()
        assertEquals(current, inventory(current.lowercase(), "1").msiCode)
        assertEquals(null, inventory(current, "0").msiCode)
        assertEquals(null, inventory("invalid", "1").msiCode)
        assertEquals(null, inventory("{00000000-0000-0000-0000-000000000000}", "1").msiCode)
    }

    @Test
    fun familyRequiresReferenceBoundToInstalledVersion() {
        val app = WindowsInventory("id", "Example", "2.0", "Test", current)
        val old = BackupProduct(Status.CONSISTENT, "Example", "1.0", previous, family)
        val ref = old.copy(productCode = current, version = "2.0")
        assertEquals(BackupProduct.Identity.EXACT, ref.identity(app, null))
        assertEquals(BackupProduct.Identity.UNKNOWN, old.identity(app, null))
        assertEquals(BackupProduct.Identity.FAMILY, old.identity(app, ref))
        assertEquals(BackupProduct.Identity.CONFLICT, old.identity(app, ref.copy(upgradeCode = previous)))
        assertEquals(BackupProduct.Identity.CONFLICT, old.identity(app, ref.copy(status = Status.OTHER_VERSION)))
        assertEquals(BackupProduct.Identity.CONFLICT, old.identity(app, old))
        assertEquals(BackupProduct.Identity.UNKNOWN, old.identity(app, ref.copy(upgradeCode = null)))
        assertEquals(BackupProduct.Identity.UNKNOWN, old.copy(status = Status.OTHER_PRODUCT).identity(app, ref))
    }

    @Test
    fun comparesWholeNameAndNumericVersion() {
        fun compare(vararg values: String) = BackupProduct.compare(values.toList(), "Editor", "v1.10").status
        assertEquals(Status.CONSISTENT, compare("EDITOR", "1.10.0.0"))
        assertEquals(Status.OTHER_PRODUCT, compare("Editor Pro", "1.10"))
        assertEquals(Status.OTHER_VERSION, compare("Editor", "1.1"))
        assertEquals(Status.OTHER_VERSION, compare("Editor", "1.10.0.1"))
        assertEquals(Status.UNKNOWN, compare("Editor", "1.10-beta"))
        assertEquals(Status.UNKNOWN, compare("Editor", ""))
        assertEquals(Status.UNKNOWN, compare("Editor", "1.10", "extra"))
    }

    @Test
    fun readsPropertiesFromDatabaseWithoutInstalling() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val dir = createTempDirectory().toFile()
        val file = File(dir, "sample package.msi")
        try {
            windowsQuery(
                "\$i=New-Object -ComObject WindowsInstaller.Installer; " +
                    "\$db=\$i.GetType().InvokeMember('OpenDatabase','InvokeMethod',\$null,\$i,@([string]\$env:ZENTRA_FILE,[int]3)); " +
                    "foreach (\$sql in @('CREATE TABLE Property (Property CHAR(72) NOT NULL, Value CHAR(255) NOT NULL PRIMARY KEY Property)'," +
                    "'INSERT INTO Property (Property, Value) VALUES (''ProductName'', ''Example'')'," +
                    "'INSERT INTO Property (Property, Value) VALUES (''ProductCode'', ''$current'')'," +
                    "'INSERT INTO Property (Property, Value) VALUES (''UpgradeCode'', ''$family'')'," +
                    "'INSERT INTO Property (Property, Value) VALUES (''ProductVersion'', ''1.2.0'')')) { " +
                    "\$v=\$db.GetType().InvokeMember('OpenView','InvokeMethod',\$null,\$db,@(\$sql)); " +
                    "\$v.GetType().InvokeMember('Execute','InvokeMethod',\$null,\$v,\$null) }; " +
                    "\$db.GetType().InvokeMember('Commit','InvokeMethod',\$null,\$db,\$null)",
                file,
            )
            val metadata = BackupProduct.inspect(file, "Example", "v1.2")
            assertEquals(Status.CONSISTENT, metadata.status)
            assertEquals(current, metadata.productCode)
            assertEquals(family, metadata.upgradeCode)
        } finally {
            file.delete()
            dir.delete()
        }
    }

    @Test
    fun readsSystemExecutableWithoutRunningIt() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val shell = File(System.getenv("SystemRoot"), "System32/WindowsPowerShell/v1.0/powershell.exe")
        val actual = BackupProduct.inspect(shell, "Fixture", "1.0")
        assertEquals(Status.OTHER_PRODUCT, actual.status)
        assertFalse(actual.version.isNullOrBlank())
    }
}
