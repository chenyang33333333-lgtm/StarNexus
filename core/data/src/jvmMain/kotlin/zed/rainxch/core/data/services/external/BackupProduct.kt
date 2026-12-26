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
        val current = installed?.msiCode
        if (current == null || status != Status.CONSISTENT || productCode == null) return Identity.UNKNOWN
        return when {
            reference == null -> directIdentity(current, null)
            reference.status == Status.UNKNOWN || reference.productCode == null -> Identity.UNKNOWN
            reference.status != Status.CONSISTENT || reference.productCode != current -> Identity.CONFLICT
            upgradeCode != null && reference.upgradeCode != null && upgradeCode != reference.upgradeCode -> Identity.CONFLICT
            else -> directIdentity(current, reference)
        }
    }

    private fun directIdentity(
        current: String,
        reference: BackupProduct?,
    ): Identity =
        when {
            productCode == current -> Identity.EXACT
            upgradeCode != null && upgradeCode == reference?.upgradeCode -> Identity.FAMILY
            else -> Identity.UNKNOWN
        }

    companion object {
        private const val NAME_AND_VERSION_COUNT = 2
        private const val MSI_FIELD_COUNT = 4
        private const val MSI_PRODUCT_CODE_INDEX = 2
        private const val MSI_UPGRADE_CODE_INDEX = 3
        private const val MAX_FIELD_LENGTH = 256

        private val codePattern = Regex("[{][0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}[}]")

        internal fun guid(raw: String) = raw.uppercase().takeIf {
            codePattern.matches(it) && it != "{00000000-0000-0000-0000-000000000000}"
        }

        private val numeric = Regex("[vV]?[0-9]{1,9}(?:[.][0-9]{1,9}){1,3}")

        internal fun inspect(file: File, expectedName: String, tag: String): BackupProduct {
            val command =
                when (file.extension.lowercase()) {
                    "exe" ->
                        "\$v=[Diagnostics.FileVersionInfo]::GetVersionInfo(\$env:ZENTRA_FILE); " +
                            "\$v.ProductName; \$v.ProductVersion"
                    "msi" ->
                        "\$i=New-Object -ComObject WindowsInstaller.Installer; " +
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
                fromQuery(windowsQuery(command, file), file.extension.equals("msi", true), expectedName, tag)
            } catch (_: IOException) {
                BackupProduct(Status.UNKNOWN)
            }
        }

        private fun fromQuery(
            lines: List<String>,
            msi: Boolean,
            expectedName: String,
            tag: String,
        ): BackupProduct =
            when {
                !msi -> compare(lines, expectedName, tag)
                lines.size != MSI_FIELD_COUNT || lines.take(NAME_AND_VERSION_COUNT).any { it == "-" } ->
                    BackupProduct(Status.UNKNOWN)
                else ->
                    compare(lines.take(NAME_AND_VERSION_COUNT), expectedName, tag).copy(
                        productCode = guid(lines[MSI_PRODUCT_CODE_INDEX]),
                        upgradeCode = guid(lines[MSI_UPGRADE_CODE_INDEX]),
                    )
            }

        internal fun compare(lines: List<String>, expectedName: String, tag: String): BackupProduct {
            val readable =
                lines.size == NAME_AND_VERSION_COUNT && expectedName.isNotBlank() &&
                    lines.all { it.isNotBlank() && it.length <= MAX_FIELD_LENGTH && it.none(Char::isISOControl) }
            if (!readable) return BackupProduct(Status.UNKNOWN)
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
