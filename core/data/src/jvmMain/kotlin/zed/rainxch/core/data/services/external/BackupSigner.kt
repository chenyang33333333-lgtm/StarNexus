package zed.rainxch.core.data.services.external

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zed.rainxch.core.data.network.DesktopDigestVerifier
import zed.rainxch.core.data.services.WindowsPackageReview
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption

object BackupSigner {
    enum class Status { CHANGED, UNSIGNED, INVALID, UNAVAILABLE, VALID_ONLY, MATCH, DIFFERENT, REFERENCE_INVALID }

    data class Report(
        val status: Status,
        val subject: String? = null,
        val fingerprint: String? = null,
        val product: BackupProduct? = null,
        val referenceProduct: BackupProduct? = null,
    )

    suspend fun inspect(
        folder: File,
        entry: UpdateBackup.Entry,
        reference: File?,
        installed: WindowsInventory?,
        tag: String,
    ): Report = check(folder, entry, reference, {
        BackupProduct.inspect(it, installed?.label.orEmpty(), tag)
    }, {
        BackupProduct.inspect(it, installed?.label.orEmpty(), installed?.version.orEmpty())
    }) {
        WindowsPackageReview.readSignature(it)
    }

    internal suspend fun check(
        folder: File,
        entry: UpdateBackup.Entry,
        reference: File?,
        product: (File) -> BackupProduct? = { null },
        referenceProduct: (File) -> BackupProduct? = { null },
        signature: (File) -> List<String>,
    ): Report = withContext(Dispatchers.IO) {
        val file = File(folder, entry.name)
        val verifier = DesktopDigestVerifier()
        fun regular(target: File) = Files.isRegularFile(target.toPath(), LinkOption.NOFOLLOW_LINKS)
        suspend fun intact() = file.name == entry.name && regular(file) && file.length() == entry.bytes &&
            verifier.verify(file.path, entry.digest) == null

        fun read(target: File): Report {
            val lines = try {
                signature(target)
            } catch (_: IOException) {
                return Report(Status.UNAVAILABLE)
            }
            return when (lines.firstOrNull()) {
                null, "UnknownError" -> Report(Status.UNAVAILABLE)
                "NotSigned" -> Report(Status.UNSIGNED)
                "Valid" -> if (lines.size == 3 && lines[1].isNotBlank() && lines[2].matches(Regex("[a-fA-F0-9]{64}"))) {
                    Report(Status.VALID_ONLY, lines[1], lines[2].uppercase())
                } else {
                    Report(Status.UNAVAILABLE)
                }
                else -> Report(Status.INVALID)
            }
        }

        if (!intact()) return@withContext Report(Status.CHANGED)
        val signed = read(file)
        val candidate = if (signed.status == Status.VALID_ONLY) {
            if (!intact()) return@withContext Report(Status.CHANGED)
            signed.copy(product = product(file))
        } else {
            signed
        }
        val result = if (candidate.status != Status.VALID_ONLY || reference == null) {
            candidate
        } else {
            val invalid = candidate.copy(status = Status.REFERENCE_INVALID)
            try {
                if (!regular(reference) || Files.isSameFile(file.toPath(), reference.toPath())) {
                    invalid
                } else {
                    val hash = verifier.computeSha256(reference.path)
                    val ref = read(reference)
                    val same = ref.status == Status.VALID_ONLY && ref.fingerprint == candidate.fingerprint
                    val metadata = if (same && reference.extension.equals("msi", true)) referenceProduct(reference) else null
                    when {
                        hash == null || ref.status != Status.VALID_ONLY || !regular(reference) ||
                            verifier.verify(reference.path, hash) != null -> invalid
                        same -> candidate.copy(status = Status.MATCH, referenceProduct = metadata)
                        else -> candidate.copy(status = Status.DIFFERENT)
                    }
                }
            } catch (_: IOException) {
                invalid
            }
        }
        if (intact()) result else Report(Status.CHANGED)
    }
}
