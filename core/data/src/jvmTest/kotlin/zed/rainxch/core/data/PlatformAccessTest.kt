package zed.rainxch.core.data

import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import zed.rainxch.core.domain.network.ProxyTestOutcome
import zed.rainxch.core.domain.system.deleteLocalFile
import zed.rainxch.core.domain.system.hasLocalDownload
import zed.rainxch.core.domain.system.matchesLocalDownload

class PlatformAccessTest {
    @Test
    fun onlyMatchingRegularFilesAreAccepted() {
        val root = createTempDirectory("sn-files").toFile()
        val file = root.resolve("sample.zip")
        try {
            assertFalse(deleteLocalFile(root.path))
            assertFalse(hasLocalDownload(root.path))
            file.writeText("")
            assertFalse(hasLocalDownload(file.path))
            file.writeText("abc")
            assertTrue(hasLocalDownload(file.path))
            assertTrue(matchesLocalDownload(file.path, file.name, 3))
            assertFalse(matchesLocalDownload(file.path, "different.zip", 3))
            assertFalse(matchesLocalDownload(file.path, file.name, 4))
            assertTrue(deleteLocalFile(file.path))
            assertFalse(file.exists())
        } finally {
            file.delete()
            root.delete()
        }
    }

    @Test
    fun proxyErrorsAndProfileKeysRemainCompatible() {
        assertEquals(ProxyTestOutcome.Failure.Timeout, proxyIoFailure(java.net.SocketTimeoutException()))
        assertEquals(ProxyTestOutcome.Failure.DnsFailure, proxyIoFailure(java.net.UnknownHostException()))
        assertEquals(ProxyTestOutcome.Failure.ProxyUnreachable, proxyIoFailure(java.net.ConnectException()))
        val url = "https://example.org/模型"
        val old = java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).toHexString()
        assertEquals(old, profileKeyDigest(url))
    }
}
