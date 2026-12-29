package zed.rainxch.core.domain.system

expect fun matchesLocalDownload(path: String, name: String, bytes: Long): Boolean
expect fun localFileExists(path: String): Boolean
expect fun deleteLocalFile(path: String): Boolean
expect fun hasLocalDownload(path: String): Boolean
