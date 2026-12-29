package zed.rainxch.core.domain.system

import java.io.File

actual fun matchesLocalDownload(path: String, name: String, bytes: Long): Boolean =
    File(path).let { it.isFile && it.name == name && it.length() == bytes }

actual fun localFileExists(path: String): Boolean = File(path).exists()

actual fun deleteLocalFile(path: String): Boolean = File(path).let { it.isFile && it.delete() }

actual fun hasLocalDownload(path: String): Boolean = File(path).let { it.isFile && it.length() > 0 }
