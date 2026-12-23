package zed.rainxch.core.data.services.external

import zed.rainxch.core.data.services.windowsQuery
import java.io.File
import java.io.IOException

data class BackupProduct(
    val status: Status,
    val name: String? = null,
    val version: String? = null,
    val productCode: String? = null,
    val upgradeCode: String? = null,
) {
    enum class Status { CONSISTENT, OTHER_PRODUCT, OTHER_VERSION, UNKNOWN }
    enum class Identity { EXACT, FAMILY, CONFLICT, UNKNOWN }

    fun identity(installed: WindowsInventory?, reference: BackupProduct?): Identity {
        val current = installed?.msiCode ?: return Identity.UNKNOWN
        if (status != Status.CONSISTENT || productCode == null) return Identity.UNKNOWN
        if (reference != null) {
            if (reference.status == Status.UNKNOWN || reference.productCode == null) return Identity.UNKNOWN
            if (reference.status != Status.CONSISTENT || reference.productCode != current) return Identity.CONFLICT
            if (upgradeCode != null && reference.upgradeCode != null && upgradeCode != reference.upgradeCode) {
                return Identity.CONFLICT
            }
        }
        return when {
            productCode == current -> Identity.EXACT
            upgradeCode != null && upgradeCode == reference?.upgradeCode -> Identity.FAMILY
            else -> Identity.UNKNOWN
        }
    }

    companion object {
        private val codePattern = Regex("[{][0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}[}]")

        internal fun guid(raw: String) = raw.uppercase().takeIf {
            codePattern.matches(it) && it != "{00000000-0000-0000-0000-000000000000}"
        }

        private val numeric = Regex("[vV]?[0-9]{1,9}(?:[.][0-9]{1,9}){1,3}")

        internal fun inspect(file: File, expectedName: String, tag: String): BackupProduct {
            val command = when (file.extension.lowercase()) {
                "exe" -> "\$v=[Diagnostics.FileVersionInfo]::GetVersionInfo(\$env:ZENTRA_FILE); " +
                    "\$v.ProductName; \$v.ProductVersion"
                "msi" -> "\$i=New-Object -ComObject WindowsInstaller.Installer; " +
                    "\$db=\$i.GetType().InvokeMember('OpenDatabase','InvokeMethod',\$null,\$i,@([string]\$env:ZENTRA_FILE,[int]0)); " +
                    "foreach (\$key in 'ProductName','ProductVersion','ProductCode','UpgradeCode') { " +
                    "\$sql='SELECT Value FROM Property WHERE Property = ''' + \$key + ''''; " +
                    "\$view=\$db.GetType().InvokeMember('OpenView','InvokeMethod',\$null,\$db,@(\$sql)); " +
                    "\$view.GetType().InvokeMember('Execute','InvokeMethod',\$null,\$view,\$null) | Out-Null; " +
                    "\$r=\$view.GetType().InvokeMember('Fetch','InvokeMethod',\$null,\$view,\$null); " +
                    "if (\$null -eq \$r) { '-' } else { " +
                    "\$r.GetType().InvokeMember('StringData','GetProperty',\$null,\$r,@(1)) } }"
                else -> return BackupProduct(Status.UNKNOWN)
            }
            return try {
                val lines = windowsQuery(command, file)
                if (file.extension.equals("msi", true)) {
                    if (lines.size != 4 || lines.take(2).contains("-")) return BackupProduct(Status.UNKNOWN)
                    compare(lines.take(2), expectedName, tag).copy(productCode = guid(lines[2]), upgradeCode = guid(lines[3]))
                } else {
                    compare(lines, expectedName, tag)
                }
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
