package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.windowsQuery
import java.io.File
import java.io.IOException

data class BackupProduct(val status: Status, val name: String? = null, val version: String? = null) {
    enum class Status { CONSISTENT, OTHER_PRODUCT, OTHER_VERSION, UNKNOWN }

    companion object {
        private val numeric = Regex("[vV]?[0-9]{1,9}(?:[.][0-9]{1,9}){1,3}")

        internal fun inspect(file: File, expectedName: String, tag: String): BackupProduct {
            val command = when (file.extension.lowercase()) {
                "exe" -> "\$v=[Diagnostics.FileVersionInfo]::GetVersionInfo(\$env:ZENTRA_FILE); " +
                    "\$v.ProductName; \$v.ProductVersion"
                "msi" -> "\$i=New-Object -ComObject WindowsInstaller.Installer; " +
                    "\$db=\$i.GetType().InvokeMember('OpenDatabase','InvokeMethod',\$null,\$i,@([string]\$env:ZENTRA_FILE,[int]0)); " +
                    "foreach (\$key in 'ProductName','ProductVersion') { " +
                    "\$sql='SELECT Value FROM Property WHERE Property = ''' + \$key + ''''; " +
                    "\$view=\$db.GetType().InvokeMember('OpenView','InvokeMethod',\$null,\$db,@(\$sql)); " +
                    "\$view.GetType().InvokeMember('Execute','InvokeMethod',\$null,\$view,\$null) | Out-Null; " +
                    "\$r=\$view.GetType().InvokeMember('Fetch','InvokeMethod',\$null,\$view,\$null); " +
                    "\$r.GetType().InvokeMember('StringData','GetProperty',\$null,\$r,@(1)) }"
                else -> return BackupProduct(Status.UNKNOWN)
            }
            return try {
                compare(windowsQuery(command, file), expectedName, tag)
            } catch (_: IOException) {
                BackupProduct(Status.UNKNOWN)
            }
        }

        internal fun compare(lines: List<String>, expectedName: String, tag: String): BackupProduct {
            if (lines.size != 2 || expectedName.isBlank() ||
                lines.any { it.isBlank() || it.length > 256 || it.any(Char::isISOControl) }
            ) return BackupProduct(Status.UNKNOWN)
            val name = lines[0].trim()
            val version = lines[1].trim()
            fun parts(value: String) = value.trimStart('v', 'V').split('.').map { it.toInt() }.dropLastWhile { it == 0 }
            val status = when {
                !name.equals(expectedName.trim(), true) -> Status.OTHER_PRODUCT
                !numeric.matches(version) || !numeric.matches(tag) -> Status.UNKNOWN
                parts(version) != parts(tag) -> Status.OTHER_VERSION
                else -> Status.CONSISTENT
            }
            return BackupProduct(status, name, version)
        }
    }
}
