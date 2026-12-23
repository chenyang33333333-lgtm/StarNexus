package zed.rainxch.core.data.services.external

enum class RollbackBlock {
    VERSION,
    SIGNATURE,
    PRODUCT,
    REFERENCE,
    IDENTITY,
    SUPPORT,
    ;

    companion object {
        fun evaluate(assessment: BackupAssessment, report: BackupSigner.Report): RollbackBlock {
            if (assessment.status != BackupAssessment.Status.OLDER_VERSION) return VERSION
            if (report.status != BackupSigner.Status.MATCH && report.status != BackupSigner.Status.VALID_ONLY) return SIGNATURE
            val product = report.product
            if (product?.status != BackupProduct.Status.CONSISTENT) return PRODUCT
            if (assessment.installer?.name?.endsWith(".msi", true) != true) return IDENTITY
            if (report.status != BackupSigner.Status.MATCH || report.referenceProduct == null) return REFERENCE
            return when (product.identity(assessment.installed, report.referenceProduct)) {
                BackupProduct.Identity.CONFLICT, BackupProduct.Identity.UNKNOWN -> IDENTITY
                BackupProduct.Identity.EXACT, BackupProduct.Identity.FAMILY -> SUPPORT
            }
        }
    }
}
