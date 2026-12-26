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
            val product = report.product
            val matched = report.status == BackupSigner.Status.MATCH
            return when {
                assessment.status != BackupAssessment.Status.OLDER_VERSION -> VERSION
                !matched && report.status != BackupSigner.Status.VALID_ONLY -> SIGNATURE
                product?.status != BackupProduct.Status.CONSISTENT -> PRODUCT
                assessment.installer?.name?.endsWith(".msi", true) != true -> IDENTITY
                !matched || report.referenceProduct == null -> REFERENCE
                else -> support(assessment, requireNotNull(product), requireNotNull(report.referenceProduct))
            }
        }

        private fun support(
            assessment: BackupAssessment,
            product: BackupProduct,
            reference: BackupProduct,
        ): RollbackBlock =
            when (product.identity(assessment.installed, reference)) {
                BackupProduct.Identity.CONFLICT, BackupProduct.Identity.UNKNOWN -> IDENTITY
                BackupProduct.Identity.EXACT, BackupProduct.Identity.FAMILY -> SUPPORT
            }
    }
}
