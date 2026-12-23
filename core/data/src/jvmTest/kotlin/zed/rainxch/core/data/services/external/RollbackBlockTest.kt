package zed.rainxch.core.data.services.external

import kotlin.test.Test
import kotlin.test.assertEquals

class RollbackBlockTest {
    private val code = "{12345678-ABCD-1234-5678-123456789ABC}"
    private val app = WindowsInventory("id", "Editor", "2.0", "Test", code)
    private val entry = UpdateBackup.Entry("editor.msi", 10, "sha256:" + "a".repeat(64))
    private val assessment = BackupAssessment(BackupAssessment.Status.OLDER_VERSION, app, entry)
    private val old = BackupProduct(BackupProduct.Status.CONSISTENT, "Editor", "1.0", code)
    private val signed = BackupSigner.Report(
        BackupSigner.Status.MATCH, "Test", "b".repeat(64), old, old.copy(version = "2.0"),
    )

    @Test
    fun identityDoesNotGrantPermissionToDowngrade() {
        assertEquals(RollbackBlock.SUPPORT, RollbackBlock.evaluate(assessment, signed))
        val conflict = signed.copy(referenceProduct = old.copy(status = BackupProduct.Status.OTHER_VERSION))
        assertEquals(RollbackBlock.IDENTITY, RollbackBlock.evaluate(assessment, conflict))
        val exe = assessment.copy(installer = entry.copy(name = "editor.exe"))
        assertEquals(RollbackBlock.IDENTITY, RollbackBlock.evaluate(exe, signed))
        val current = assessment.copy(status = BackupAssessment.Status.SAME_VERSION)
        assertEquals(RollbackBlock.VERSION, RollbackBlock.evaluate(current, signed))
    }

    @Test
    fun explainsMissingEvidence() {
        fun reason(report: BackupSigner.Report) = RollbackBlock.evaluate(assessment, report)
        assertEquals(RollbackBlock.REFERENCE, reason(signed.copy(referenceProduct = null)))
        assertEquals(RollbackBlock.PRODUCT, reason(signed.copy(product = null)))
        assertEquals(RollbackBlock.SIGNATURE, reason(signed.copy(status = BackupSigner.Status.DIFFERENT)))
        assertEquals(RollbackBlock.SIGNATURE, reason(signed.copy(status = BackupSigner.Status.CHANGED)))
    }
}
