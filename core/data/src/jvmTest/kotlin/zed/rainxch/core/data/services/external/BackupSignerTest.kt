package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.network.DesktopDigestVerifier
import zed.rainxch.core.data.services.external.BackupSigner.Status
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class BackupSignerTest {
    private val valid = listOf("Valid", "Publisher", "a".repeat(64))

    private fun fixture(block: suspend (File, File, UpdateBackup.Entry) -> Unit) = runBlocking {
        val dir = createTempDirectory().toFile()
        val file = File(dir, "old.exe")
        val ref = File(dir, "reference.msi")
        try {
            file.writeText("old")
            ref.writeText("new")
            val digest = requireNotNull(DesktopDigestVerifier().computeSha256(file.path))
            block(file, ref, UpdateBackup.Entry(file.name, file.length(), digest))
        } finally {
            file.delete()
            ref.delete()
            dir.delete()
        }
    }

    @Test
    fun comparesCertificateInsteadOfSubject() = fixture { file, ref, entry ->
        assertEquals(Status.MATCH, BackupSigner.check(file.parentFile, entry, ref) { valid }.status)
        val different = BackupSigner.check(file.parentFile, entry, ref) {
            if (it == ref) valid.take(2) + "b".repeat(64) else valid
        }
        assertEquals(Status.DIFFERENT, different.status)
        assertEquals(Status.VALID_ONLY, BackupSigner.check(file.parentFile, entry, null) { valid }.status)
        assertEquals(Status.REFERENCE_INVALID, BackupSigner.check(file.parentFile, entry, file) { valid }.status)
    }

    @Test
    fun certificateMatchDoesNotOverrideWrongProduct() = fixture { file, ref, entry ->
        val report = BackupSigner.check(file.parentFile, entry, ref, {
            BackupProduct.compare(listOf("Other", "1.0"), "Expected", "1.0")
        }) { valid }
        assertEquals(Status.MATCH, report.status)
        assertEquals(BackupProduct.Status.OTHER_PRODUCT, report.product?.status)
        val changed = BackupSigner.check(file.parentFile, entry, ref, {
            it.writeText("xyz")
            BackupProduct(BackupProduct.Status.CONSISTENT)
        }) { valid }
        assertEquals(BackupSigner.Report(Status.CHANGED), changed)
    }

    @Test
    fun rejectsMissingEvidence() = fixture { file, ref, entry ->
        suspend fun status(lines: List<String>) = BackupSigner.check(file.parentFile, entry, ref) { lines }.status
        assertEquals(Status.UNSIGNED, status(listOf("NotSigned")))
        assertEquals(Status.INVALID, status(listOf("HashMismatch")))
        assertEquals(Status.UNAVAILABLE, status(valid.take(2)))
        assertEquals(Status.UNAVAILABLE, BackupSigner.check(file.parentFile, entry, ref) { throw IOException() }.status)
        assertEquals(Status.REFERENCE_INVALID, BackupSigner.check(file.parentFile, entry, ref) {
            if (it == ref) listOf("NotSigned") else valid
        }.status)
    }

    @Test
    fun detectsReplacementDuringInspection() = fixture { file, ref, entry ->
        assertEquals(Status.REFERENCE_INVALID, BackupSigner.check(file.parentFile, entry, ref) {
            if (it == ref) ref.writeText("xyz")
            valid
        }.status)
        assertEquals(Status.CHANGED, BackupSigner.check(file.parentFile, entry, ref) {
            file.writeText("xyz")
            valid
        }.status)
        assertEquals(Status.CHANGED, BackupSigner.check(file.parentFile, entry, ref) { error("unexpected") }.status)
    }
}
