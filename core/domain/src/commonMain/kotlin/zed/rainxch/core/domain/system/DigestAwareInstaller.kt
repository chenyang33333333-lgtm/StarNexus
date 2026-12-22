package zed.rainxch.core.domain.system

interface DigestAwareInstaller : Installer {
    suspend fun installWithDigest(
        filePath: String,
        extOrMime: String,
        expectedDigest: String?,
    ): InstallOutcome
}

suspend fun Installer.installWithDigest(
    filePath: String,
    extOrMime: String,
    expectedDigest: String?,
): InstallOutcome =
    if (this is DigestAwareInstaller) {
        installWithDigest(filePath, extOrMime, expectedDigest)
    } else {
        install(filePath, extOrMime)
    }
