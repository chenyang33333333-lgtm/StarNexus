package zed.rainxch.core.data.services.external

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.security.MessageDigest
import java.util.jar.Manifest
import java.util.zip.CRC32
import java.util.zip.ZipFile

// 仅接受演练模板的两个条目，读取字节时不加载类。
internal object SourceJar {
    private const val LIMIT = 4 * 1024 * 1024
    private const val MANIFEST = "META-INF/MANIFEST.MF"
    private const val MAIN = "Main.class"

    suspend fun verify(output: SourceBuild.Output): Boolean {
        val file = output.file
        if (file.fileName.toString() != "app.jar" || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return false
        if (Files.size(file) !in 1L..LIMIT.toLong() || digest(file) != output.sha256) return false
        ZipFile(file.toFile()).use { zip ->
            if (zip.size() != 2) return false
            val manifest = content(zip, MANIFEST) ?: return false
            val attributes = Manifest(manifest.inputStream()).mainAttributes
            if (attributes.getValue("Main-Class") != "Main" || attributes.getValue("Class-Path") != null) return false
            val main = content(zip, MAIN) ?: return false
            if (main.size < 10 || main.take(4).map { it.toInt() and 255 } != listOf(202, 254, 186, 190)) return false
            if (main[6].toInt() != 0 || main[7].toInt() !in 45..65) return false
        }
        return digest(file) == output.sha256
    }

    private fun content(zip: ZipFile, name: String): ByteArray? {
        val entry = zip.getEntry(name) ?: return null
        if (entry.size !in 1L..LIMIT.toLong()) return null
        val bytes = zip.getInputStream(entry).use { it.readNBytes(entry.size.toInt() + 1) }
        return bytes.takeIf { it.size.toLong() == entry.size && CRC32().apply { update(it) }.value == entry.crc }
    }

    private suspend fun digest(file: Path): String {
        currentCoroutineContext().ensureActive()
        val bytes = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS).use { it.readNBytes(LIMIT + 1) }
        return MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
    }
}
