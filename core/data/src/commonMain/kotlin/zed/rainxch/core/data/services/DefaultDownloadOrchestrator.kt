package zed.rainxch.core.data.services

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import zed.rainxch.core.data.data_source.TokenStore
import zed.rainxch.core.data.download.AssetSourceGoneException
import zed.rainxch.core.data.download.AssetSourceRefetcher
import zed.rainxch.core.data.network.GithubAssetAuth
import zed.rainxch.core.domain.model.account.github.GithubAsset
import zed.rainxch.core.domain.model.installation.DownloadProgress
import zed.rainxch.core.domain.model.installation.InstallSource
import zed.rainxch.core.domain.model.installation.InstalledApp
import zed.rainxch.core.domain.model.installation.markPending
import zed.rainxch.core.domain.model.installation.withLatestSnapshot
import zed.rainxch.core.domain.network.AssetIdentity
import zed.rainxch.core.domain.network.DigestVerifier
import zed.rainxch.core.domain.network.Downloader
import zed.rainxch.core.domain.repository.InstalledAppsRepository
import zed.rainxch.core.domain.system.DownloadOrchestrator
import zed.rainxch.core.domain.system.DownloadSpec
import zed.rainxch.core.domain.system.DownloadStage
import zed.rainxch.core.domain.system.InstallOutcome
import zed.rainxch.core.domain.system.InstallPolicy
import zed.rainxch.core.domain.system.Installer
import zed.rainxch.core.domain.system.installWithDigest
import zed.rainxch.core.domain.system.MultiSourceDownloader
import zed.rainxch.core.domain.system.OrchestratedDownload
import zed.rainxch.core.domain.system.PendingInstallNotifier
import zed.rainxch.core.domain.system.SystemInstallSerializer
import zed.rainxch.core.domain.utils.AssetFileName
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlin.time.Clock

class DefaultDownloadOrchestrator(
    private val downloader: Downloader,
    private val multiSourceDownloader: MultiSourceDownloader,
    private val assetSourceRefetcher: AssetSourceRefetcher,
    private val digestVerifier: DigestVerifier,
    private val installer: Installer,
    private val installedAppsRepository: InstalledAppsRepository,
    private val pendingInstallNotifier: PendingInstallNotifier,
    private val appScope: CoroutineScope,
    private val systemInstallSerializer: SystemInstallSerializer,
    private val tokenStore: TokenStore,
) : DownloadOrchestrator {
    private companion object {
        private const val DEFAULT_MAX_CONCURRENT = 3
        private const val QUEUE_POLL_DELAY_MS = 200L
    }

    private val _downloads = MutableStateFlow<Map<String, OrchestratedDownload>>(emptyMap())
    override val downloads: StateFlow<Map<String, OrchestratedDownload>> = _downloads.asStateFlow()

    private val stateMutex = Mutex()

    private val activeJobs = mutableMapOf<String, Job>()

    private var orphanSweepStarted = false

    override fun observe(packageName: String): Flow<OrchestratedDownload?> =
        _downloads
            .map { it[packageName] }
            .distinctUntilChanged()

    private fun initialEntry(spec: DownloadSpec, id: String): OrchestratedDownload =
            OrchestratedDownload(
                id = id,
                packageName = spec.packageName,
                repoOwner = spec.repoOwner,
                repoName = spec.repoName,
                repoId = spec.repoId,
                sourceHost = spec.sourceHost,
                repoOwnerAvatarUrl = spec.repoOwnerAvatarUrl,
                repoDescription = spec.repoDescription,
                displayAppName = spec.displayAppName,
                assetName = spec.asset.name,
                assetSize = spec.asset.size,
                assetId = spec.asset.id,
                assetDigest = spec.asset.digest,
                downloadUrl = spec.asset.downloadUrl,
                releaseTag = spec.releaseTag,
                releaseId = spec.releaseId,
                filePath = null,
                installPolicy = spec.installPolicy,
                stage = DownloadStage.Queued,
                requireReviewedAsset = spec.requireReviewedAsset,
                progressPercent = null,
            )

    override suspend fun restoreReviewed(spec: DownloadSpec): Boolean {
        val restored = restoredEntry(spec) ?: return false
        val name = AssetFileName.scoped(spec.repoOwner, spec.repoName, spec.asset.name)
        return stateMutex.withLock {
            val clash =
                _downloads.value.values.any {
                    it.packageName.equals(spec.packageName, true) ||
                        AssetFileName.scoped(it.repoOwner, it.repoName, it.assetName) == name
                }
            if (!clash) _downloads.update { it + (spec.packageName to restored) }
            !clash
        }
    }

    private suspend fun restoredEntry(spec: DownloadSpec): OrchestratedDownload? {
        val eligible =
            spec.requireReviewedAsset && spec.installPolicy == InstallPolicy.DeferUntilUserAction &&
                spec.asset.hasPublishedSha256() && spec.asset.size > 0
        if (!eligible) return null
        val name = AssetFileName.scoped(spec.repoOwner, spec.repoName, spec.asset.name)
        val path = downloader.getDownloadedFilePath(name)
        val initial = initialEntry(spec, generateId())
        val intact =
            path != null && zed.rainxch.core.domain.system.matchesLocalDownload(path, name, spec.asset.size) &&
                digestVerifier.verify(path, requireNotNull(spec.asset.digest)) == null
        return when {
            path == null -> initial.copy(stage = DownloadStage.Paused)
            intact ->
                initial.copy(
                    stage = DownloadStage.AwaitingInstall,
                    filePath = path,
                    parkedFileDigest = spec.asset.digest,
                    bytesDownloaded = spec.asset.size,
                    progressPercent = 100,
                )
            else -> null
        }
    }

    override suspend fun enqueue(spec: DownloadSpec): String {
        if (spec.requireReviewedAsset) {
            require(spec.installPolicy == InstallPolicy.DeferUntilUserAction && spec.asset.hasPublishedSha256())
        }
        val id = generateId()
        val initial = initialEntry(spec, id)
        stateMutex.withLock { mergeEntry(spec, initial) }?.let { return it }

        maybeReclaimOrphanedPartials()

        val job = launchDownload(spec)
        stateMutex.withLock {
            activeJobs[spec.packageName] = job
        }
        return id
    }

    private fun launchDownload(spec: DownloadSpec) =
        appScope.launch {
            try {
                runDownload(spec)
            } catch (e: CancellationException) {
                Logger.d { "Orchestrator: download cancelled for ${spec.packageName}" }
                throw e
            } catch (t: Throwable) {
                Logger.e(t) { "Orchestrator: download/install failed for ${spec.packageName}" }
                markFailed(spec.packageName, t.message)
            } finally {
                stateMutex.withLock {
                    if (activeJobs[spec.packageName]?.isCompleted == true ||
                        activeJobs[spec.packageName] == null
                    ) {
                        activeJobs.remove(spec.packageName)
                    }
                }
            }
        }

    private fun mergeEntry(
        spec: DownloadSpec,
        initial: OrchestratedDownload,
    ): String? {
        val existing = _downloads.value[spec.packageName]
        if (existing != null && existing.stage !in listOf(DownloadStage.Completed, DownloadStage.Cancelled)) {
            require(sameSource(existing, spec)) { "Download source conflict" }
        }
        if (existing == null || !reusable(existing)) {
            _downloads.update { it + (spec.packageName to initial) }
            return null
        }
        require(existing.assetName == spec.asset.name && existing.releaseTag == spec.releaseTag &&
            existing.assetId == spec.asset.id && existing.assetDigest == spec.asset.digest &&
            existing.downloadUrl == spec.asset.downloadUrl
        ) { "Download asset conflict" }
        require(existing.requireReviewedAsset == spec.requireReviewedAsset) { "Download approval conflict" }
        if (existing.installPolicy != spec.installPolicy &&
            existing.installPolicy.priority < spec.installPolicy.priority
        ) {
            _downloads.update { state ->
                state + (spec.packageName to existing.copy(installPolicy = spec.installPolicy))
            }
        }
        return existing.id
    }

    private fun sameSource(
        existing: OrchestratedDownload,
        spec: DownloadSpec,
    ): Boolean =
        (existing.sourceHost ?: "github.com").equals(spec.sourceHost ?: "github.com", true) &&
            existing.repoOwner.equals(spec.repoOwner, true) &&
            existing.repoName.equals(spec.repoName, true) &&
            (existing.repoId == null || spec.repoId == null || existing.repoId == spec.repoId)

    private fun reusable(existing: OrchestratedDownload): Boolean =
        existing.stage != DownloadStage.Failed &&
            existing.stage != DownloadStage.Cancelled &&
            existing.stage != DownloadStage.Paused &&
            existing.stage != DownloadStage.Completed &&
            !existing.lostItsFile()

    private suspend fun maybeReclaimOrphanedPartials() {
        val shouldSweep =
            stateMutex.withLock {
                if (orphanSweepStarted) {
                    false
                } else {
                    orphanSweepStarted = true
                    true
                }
            }
        if (!shouldSweep) return

        val claimed =
            _downloads.value.values
                .map { AssetFileName.scoped(it.repoOwner, it.repoName, it.assetName) }
                .toSet()
        appScope.launch {
            try {
                val removed = downloader.reclaimOrphanedPartials(claimed)
                if (removed > 0) {
                    Logger.d { "Orchestrator: reclaimed $removed orphaned partial file(s)" }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e) { "Orchestrator: orphan partial reclaim failed" }
            }
        }
    }

    private fun OrchestratedDownload.lostItsFile(): Boolean =
        (stage == DownloadStage.AwaitingInstall || stage == DownloadStage.Installing) &&
            filePath?.let { !zed.rainxch.core.domain.system.localFileExists(it) } == true

    private suspend fun awaitDownloadSlot() {
        while (true) {
            val activeNow =
                stateMutex.withLock {
                    _downloads.value.values.count { it.stage == DownloadStage.Downloading }
                }
            if (activeNow < DEFAULT_MAX_CONCURRENT) break
            kotlinx.coroutines.delay(QUEUE_POLL_DELAY_MS)
        }
    }

    private suspend fun streamProgress(
        packageName: String,
        flow: Flow<DownloadProgress>,
    ) {
        flow.collect { progress ->
            updateEntry(packageName) {
                it.copy(
                    progressPercent = progress.percent,
                    bytesDownloaded = progress.bytesDownloaded,
                    totalBytes = progress.totalBytes ?: it.totalBytes,
                )
            }
        }
    }

    private class Attempt(
        var spec: DownloadSpec,
        var identity: AssetIdentity,
    )

    private suspend fun retryViaAuthenticatedAssetApi(
        failure: Throwable,
        attempt: Attempt,
        scopedName: String,
    ) {
        val apiUrl = authenticatedGithubAssetUrl(attempt.spec) ?: throw failure
        Logger.w(failure) {
            "Orchestrator: primary download failed for ${attempt.spec.asset.name}, " +
                "retrying via authenticated GitHub asset API"
        }
        updateEntry(attempt.spec.packageName) {
            it.copy(bytesDownloaded = 0L, progressPercent = 0)
        }
        streamProgress(
            attempt.spec.packageName,
            downloader.download(apiUrl, scopedName, bypassMirror = true, identity = attempt.identity),
        )
    }

    private suspend fun fetchBytes(
        attempt: Attempt,
        scopedName: String,
    ): Boolean {
        try {
            streamProgress(
                attempt.spec.packageName,
                multiSourceDownloader.download(
                    attempt.spec.asset.downloadUrl,
                    scopedName,
                    identity = attempt.identity,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AssetSourceGoneException) {
            return recoverFromGone(attempt, scopedName, e)
        } catch (e: Throwable) {
            retryViaAuthenticatedAssetApi(e, attempt, scopedName)
        }
        return true
    }

    private suspend fun recoverFromGone(
        attempt: Attempt,
        scopedName: String,
        cause: AssetSourceGoneException,
    ): Boolean {
        val spec = attempt.spec
        if (spec.requireReviewedAsset) {
            markFailed(spec.packageName, "Reviewed release unavailable")
            return false
        }
        // The same-name replacement covers a rebuilt asset. A renamed one only shows up when
        // the app's tracked release is resolved again, so fall back to that before giving up.
        val refetched = assetSourceRefetcher.refetch(spec) ?: resolveTrackedReplacement(spec)
        if (refetched == null) {
            retryViaAuthenticatedAssetApi(cause, attempt, scopedName)
            return true
        }
        Logger.w(cause) {
            "Orchestrator: ${spec.asset.name} is no longer at ${spec.releaseTag}; " +
                "the repository now offers it at ${refetched.releaseTag}, retrying"
        }
        updateEntry(spec.packageName) {
            it.copy(
                bytesDownloaded = 0L,
                progressPercent = 0,
                downloadUrl = refetched.asset.downloadUrl,
                assetSize = refetched.asset.size,
                assetId = refetched.asset.id,
                assetDigest = refetched.asset.digest,
                releaseTag = refetched.releaseTag,
                releaseId = refetched.releaseId,
            )
        }
        attempt.spec = refetched
        attempt.identity =
            AssetIdentity(
                assetId = refetched.asset.id,
                digest = refetched.asset.digest,
                size = refetched.asset.size,
            )
        try {
            streamProgress(
                spec.packageName,
                multiSourceDownloader.download(
                    refetched.asset.downloadUrl,
                    scopedName,
                    identity = attempt.identity,
                ),
            )
        } catch (retry: CancellationException) {
            throw retry
        } catch (retry: Exception) {
            retryViaAuthenticatedAssetApi(retry, attempt, scopedName)
        }
        return true
    }

    private suspend fun refetchFromSource(
        attempt: Attempt,
        scopedName: String,
        filePath: String,
        mismatch: String?,
    ): String? {
        val spec = attempt.spec
        Logger.w {
            "Orchestrator: digest mismatch for ${spec.asset.name} ($mismatch); " +
                "re-fetching from the source"
        }
        runCatching { zed.rainxch.core.domain.system.deleteLocalFile(filePath) }
        runCatching { downloader.discardPartial(scopedName) }
        updateEntry(spec.packageName) {
            it.copy(progressPercent = 0, bytesDownloaded = 0L)
        }
        val sourceUrl = authenticatedGithubAssetUrl(spec) ?: spec.asset.downloadUrl
        try {
            streamProgress(
                spec.packageName,
                downloader.download(
                    sourceUrl,
                    scopedName,
                    bypassMirror = true,
                    identity = attempt.identity,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Logger.e(t) { "Orchestrator: source re-fetch failed for ${spec.asset.name}" }
            markFailed(spec.packageName, t.message)
            return null
        }
        return downloader.getDownloadedFilePath(scopedName)
            ?: throw IllegalStateException("Downloaded file missing after re-fetch: $scopedName")
    }

    private suspend fun verifyDigest(
        attempt: Attempt,
        scopedName: String,
        filePath: String,
    ): String? {
        val spec = attempt.spec
        val expectedDigest = spec.asset.digest
        val mismatch = expectedDigest?.let { digestVerifier.verify(filePath, it) }
        if (mismatch == null) {
            if (expectedDigest == null) {
                Logger.i { "No digest for ${spec.asset.name}, skipping SHA-256 verification" }
            }
            return filePath
        }
        val refetched = refetchFromSource(attempt, scopedName, filePath, mismatch) ?: return null
        val stillMismatched = digestVerifier.verify(refetched, requireNotNull(expectedDigest))
        if (stillMismatched != null) {
            Logger.w {
                "Orchestrator: digest still mismatched after the source re-fetch for " +
                    "${spec.asset.name}: $stillMismatched"
            }
            runCatching { zed.rainxch.core.domain.system.deleteLocalFile(refetched) }
            markFailed(
                spec.packageName,
                "Checksum mismatch — file may have been tampered with",
            )
        } else {
            updateEntry(spec.packageName) {
                it.copy(filePath = refetched, progressPercent = 100)
            }
        }
        return if (stillMismatched != null) null else refetched
    }

    private suspend fun runDownload(spec: DownloadSpec) {
        awaitDownloadSlot()

        val scopedName =
            AssetFileName.scoped(
                owner = spec.repoOwner,
                repo = spec.repoName,
                originalName = spec.asset.name,
            )

        if (!downloader.prepareDestination(scopedName, spec.repoName)) {
            updateEntry(spec.packageName) { it.copy(stage = DownloadStage.Paused) }
            return
        }
        updateEntry(spec.packageName) {
            it.copy(
                stage = DownloadStage.Downloading,
                bytesDownloaded = 0L,
                totalBytes = spec.asset.size.takeIf { size -> size > 0 },
            )
        }

        val attempt =
            Attempt(
                spec,
                AssetIdentity(
                    assetId = spec.asset.id,
                    digest = spec.asset.digest,
                    size = spec.asset.size,
                ),
            )

        if (!fetchBytes(attempt, scopedName)) return

        val downloaded =
            downloader.getDownloadedFilePath(scopedName)
                ?: throw IllegalStateException("Downloaded file missing: $scopedName")

        updateEntry(spec.packageName) {
            it.copy(filePath = downloaded, progressPercent = 100)
        }

        val filePath = verifyDigest(attempt, scopedName, downloaded) ?: return

        val effectiveSpec = attempt.spec
        val effectivePolicy =
            stateMutex.withLock {
                _downloads.value[spec.packageName]?.installPolicy ?: spec.installPolicy
            }

        when (effectivePolicy) {
            InstallPolicy.AlwaysInstall -> runInstall(effectiveSpec, filePath)
            InstallPolicy.InstallWhileForeground -> parkForUser(effectiveSpec, filePath, notify = false)
            InstallPolicy.DeferUntilUserAction -> parkForUser(effectiveSpec, filePath, notify = true)
        }
    }

    private suspend fun authenticatedGithubAssetUrl(spec: DownloadSpec): String? {
        if (spec.asset.id <= 0L) return null
        if (!GithubAssetAuth.isGithubHost(spec.asset.downloadUrl)) return null
        val signedIn =
            try {
                tokenStore
                    .currentToken()
                    ?.accessToken
                    ?.trim()
                    .isNullOrEmpty()
                    .not()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        if (!signedIn) return null
        return GithubAssetAuth.assetApiUrl(spec.repoOwner, spec.repoName, spec.asset.id)
    }

    // The stored URL is stale, and the release no longer serves that exact asset name. Ask the
    // tracked-release resolver for whatever the app should install now and retry once with it,
    // but only inside the same release: the download may be a version picked in Details, and a
    // different tag would install one nobody chose.
    private suspend fun resolveTrackedReplacement(spec: DownloadSpec): DownloadSpec? =
        try {
            val resolved = installedAppsRepository.resolveTrackedRelease(spec.packageName)
            when {
                resolved == null -> {
                    Logger.w {
                        "Orchestrator: ${spec.packageName} has no tracked release after " +
                            "${spec.asset.name} went 404"
                    }
                    null
                }

                resolved.release.tagName != spec.releaseTag -> {
                    Logger.w {
                        "Orchestrator: ${spec.packageName} went 404 on ${spec.releaseTag}, but it " +
                            "tracks ${resolved.release.tagName}; not swapping releases"
                    }
                    null
                }

                resolved.primaryAsset.downloadUrl == spec.asset.downloadUrl -> {
                    null
                }

                else -> {
                    Logger.i {
                        "Orchestrator: ${spec.packageName} went 404 on ${spec.asset.name}; " +
                            "retrying with ${resolved.release.tagName}/${resolved.primaryAsset.name}"
                    }
                    spec.copy(
                        asset = resolved.primaryAsset,
                        releaseTag = resolved.release.tagName,
                        releaseId = resolved.release.id,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e) { "Orchestrator: tracked-release fallback failed for ${spec.packageName}" }
            null
        }

    private suspend fun runInstall(
        spec: DownloadSpec,
        filePath: String,
    ) {
        updateEntry(spec.packageName) { it.copy(stage = DownloadStage.Installing) }
        val ext =
            spec.asset.name
                .substringAfterLast('.', "")
                .lowercase()
        var delegated = false
        var parkedTarget = false
        try {
            installer.ensurePermissionsOrThrow(ext)
            parkedTarget = parkTargetIdentity(spec, filePath)
            systemInstallSerializer.awaitFreeAndMarkPending(spec.packageName)
            val outcome = installer.installWithDigest(filePath, ext, spec.asset.digest)
            delegated = outcome == InstallOutcome.DELEGATED_TO_SYSTEM
            when (outcome) {
                InstallOutcome.COMPLETED -> {
                    systemInstallSerializer.markCompleted(spec.packageName)
                    try {
                        installedAppsRepository.setPendingInstallFilePath(spec.packageName, null)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Logger.w(e) { "Orchestrator: failed to clear pending install path" }
                    }
                    pendingInstallNotifier.clearPending(spec.packageName)
                    updateEntry(spec.packageName) {
                        it.copy(stage = DownloadStage.Completed, installOutcome = outcome)
                    }
                }

                InstallOutcome.DELEGATED_TO_SYSTEM -> {
                    Logger.i {
                        "Orchestrator: AlwaysInstall path returned DELEGATED_TO_SYSTEM " +
                            "for ${spec.packageName}; Completed-with-pending so DB row stays pending"
                    }
                    updateEntry(spec.packageName) {
                        it.copy(stage = DownloadStage.Completed, installOutcome = outcome)
                    }
                }
            }
        } catch (e: CancellationException) {
            if (!delegated) systemInstallSerializer.markCompleted(spec.packageName)
            throw e
        } catch (t: Throwable) {
            if (!delegated) systemInstallSerializer.markCompleted(spec.packageName)
            if (parkedTarget) {
                runCatching { installedAppsRepository.updatePendingStatus(spec.packageName, false) }
                    .onFailure { Logger.w(it) { "Orchestrator: failed to clear pending for ${spec.packageName}" } }
            }
            Logger.e(t) { "Orchestrator: install failed for ${spec.packageName}" }
            recordInstallError(spec.packageName, t)
        }
    }

    // Only callers that pass a release hand the install record to the orchestrator; Details writes its own.
    private suspend fun parkTargetIdentity(
        spec: DownloadSpec,
        filePath: String,
    ): Boolean {
        val releaseId = spec.releaseId ?: return false
        return try {
            val app = installedAppsRepository.getAppByPackage(spec.packageName) ?: return false
            val apkInfo = installer.getApkInfoExtractor().extractPackageInfo(filePath) ?: return false
            if (apkInfo.packageName != spec.packageName) return false
            installedAppsRepository.updateApp(
                app
                    .markPending(
                        releaseId = releaseId,
                        assetId = spec.asset.id,
                        assetDigest = spec.asset.digest,
                        releasePublishedAt =
                            app.latestReleasePublishedAt.takeIf { app.latestReleaseId == spec.releaseId },
                    ).withLatestSnapshot(
                        version = spec.releaseTag,
                        assetName = spec.asset.name,
                        assetUrl = spec.asset.downloadUrl,
                        versionName = apkInfo.versionName,
                        versionCode = apkInfo.versionCode,
                    ),
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e) { "Orchestrator: could not park install target for ${spec.packageName}" }
            false
        }
    }

    private suspend fun parkForUser(
        spec: DownloadSpec,
        filePath: String,
        notify: Boolean,
    ) {
        val downloadedDigest =
            spec.asset.digest ?: try {
                digestVerifier.computeSha256(filePath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e) { "Orchestrator: could not hash the parked file for ${spec.packageName}" }
                null
            }
        val releasePublishedAt = parkedReleasePublishedAt(spec)
        try {
            installedAppsRepository.markAwaitingInstall(
                packageName = spec.packageName,
                path = filePath,
                version = spec.releaseTag,
                assetName = spec.asset.name,
                releaseId = spec.releaseId,
                assetId = spec.asset.id.takeIf { it > 0L },
                releasePublishedAt = releasePublishedAt,
                assetDigest = downloadedDigest,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(e) { "Orchestrator: failed to persist pending install path" }
        }
        if (notify) {
            pendingInstallNotifier.notifyPending(
                packageName = spec.packageName,
                repoOwner = spec.repoOwner,
                repoName = spec.repoName,
                appName = spec.displayAppName,
                versionTag = spec.releaseTag,
            )
        }
        updateEntry(spec.packageName) {
            it.copy(stage = DownloadStage.AwaitingInstall, parkedFileDigest = downloadedDigest)
        }
    }

    private suspend fun parkedReleasePublishedAt(spec: DownloadSpec): String? =
        try {
            installedAppsRepository
                .getAppByPackage(spec.packageName)
                ?.takeIf { spec.releaseId != null && it.latestReleaseId == spec.releaseId }
                ?.latestReleasePublishedAt
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e) { "Orchestrator: could not read the parked release timestamp" }
            null
        }

    override suspend fun downgradeToDeferred(packageName: String) {
        val shouldNotify: Boolean
        val notifySpec: NotifyData?
        stateMutex.withLock {
            val existing = _downloads.value[packageName] ?: return
            when (existing.stage) {
                DownloadStage.Queued, DownloadStage.Downloading, DownloadStage.Paused -> {
                    _downloads.update { state ->
                        state + (
                            packageName to
                                existing.copy(
                                    installPolicy = InstallPolicy.DeferUntilUserAction,
                                )
                        )
                    }
                    shouldNotify = false
                    notifySpec = null
                }

                DownloadStage.AwaitingInstall -> {
                    val needsNotify =
                        existing.installPolicy == InstallPolicy.InstallWhileForeground
                    _downloads.update { state ->
                        state + (
                            packageName to
                                existing.copy(
                                    installPolicy = InstallPolicy.DeferUntilUserAction,
                                )
                        )
                    }
                    shouldNotify = needsNotify
                    notifySpec =
                        if (needsNotify) {
                            NotifyData(
                                packageName = existing.packageName,
                                repoOwner = existing.repoOwner,
                                repoName = existing.repoName,
                                appName = existing.displayAppName,
                                versionTag = existing.releaseTag,
                            )
                        } else {
                            null
                        }
                }

                DownloadStage.Installing,
                DownloadStage.Completed,
                DownloadStage.Cancelled,
                DownloadStage.Failed,
                -> {
                    shouldNotify = false
                    notifySpec = null
                }
            }
        }
        if (shouldNotify && notifySpec != null) {
            pendingInstallNotifier.notifyPending(
                packageName = notifySpec.packageName,
                repoOwner = notifySpec.repoOwner,
                repoName = notifySpec.repoName,
                appName = notifySpec.appName,
                versionTag = notifySpec.versionTag,
            )
        }
    }

    private data class NotifyData(
        val packageName: String,
        val repoOwner: String,
        val repoName: String,
        val appName: String,
        val versionTag: String,
    )

    override suspend fun cancel(packageName: String) {
        val job = stateMutex.withLock { activeJobs.remove(packageName) }
        job?.cancel()

        val entry = _downloads.value[packageName]
        if (entry != null) {
            val scopedName =
                AssetFileName.scoped(entry.repoOwner, entry.repoName, entry.assetName)
            try {
                downloader.cancelDownload(scopedName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e) { "Orchestrator: cancelDownload failed for $scopedName" }
            }

            if (entry.stage == DownloadStage.AwaitingInstall) {
                try {
                    installedAppsRepository.setPendingInstallFilePath(packageName, null)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e) { "Orchestrator: failed to clear pending path on cancel" }
                }
                try {
                    pendingInstallNotifier.clearPending(packageName)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e) { "Orchestrator: failed to clear notification on cancel" }
                }
            }
        }

        // The network call is only cut by cancelDownload above, so wait for the job after it, not before.
        job?.join()

        stateMutex.withLock {
            _downloads.update { state ->
                val current = state[packageName] ?: return@update state
                when (current.stage) {
                    DownloadStage.Queued, DownloadStage.Downloading, DownloadStage.Paused -> {
                        state + (packageName to current.copy(stage = DownloadStage.Paused))
                    }

                    else -> {
                        state - packageName
                    }
                }
            }
        }
    }

    override suspend fun resume(packageName: String) {
        val entry = _downloads.value[packageName] ?: return
        if (entry.stage != DownloadStage.Paused) return
        restart(entry)
    }

    override suspend fun retry(packageName: String) {
        val entry = _downloads.value[packageName] ?: return
        if (entry.stage != DownloadStage.Failed) return
        restart(entry)
    }

    private suspend fun restart(entry: OrchestratedDownload) {
        val spec =
            DownloadSpec(
                packageName = entry.packageName,
                repoOwner = entry.repoOwner,
                repoName = entry.repoName,
                repoId = entry.repoId,
                sourceHost = entry.sourceHost,
                repoOwnerAvatarUrl = entry.repoOwnerAvatarUrl,
                repoDescription = entry.repoDescription,
                asset =
                    GithubAsset(
                        id = entry.assetId,
                        name = entry.assetName,
                        contentType = "",
                        size = entry.assetSize,
                        downloadUrl = entry.downloadUrl,
                        digest = entry.assetDigest,
                    ),
                displayAppName = entry.displayAppName,
                installPolicy = entry.installPolicy,
                requireReviewedAsset = entry.requireReviewedAsset,
                releaseTag = entry.releaseTag,
                releaseId = entry.releaseId,
            )
        enqueue(spec)
    }

    override suspend fun discard(packageName: String) {
        val entry = _downloads.value[packageName]
        cancel(packageName)
        stateMutex.withLock {
            _downloads.update { it - packageName }
        }
        if (entry != null) {
            val scopedName =
                AssetFileName.scoped(entry.repoOwner, entry.repoName, entry.assetName)
            try {
                downloader.discardPartial(scopedName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e) { "Orchestrator: discardPartial failed for $scopedName" }
            }
            if (entry.stage == DownloadStage.AwaitingInstall || entry.stage == DownloadStage.Failed) {
                entry.filePath?.let { path ->
                    try {
                        zed.rainxch.core.domain.system.deleteLocalFile(path)
                    } catch (e: Exception) {
                        Logger.w(e) { "Orchestrator: could not delete finished file $path" }
                    }
                }
            }
        }
    }

    override suspend fun installPending(packageName: String): InstallOutcome? {
        val entry =
            _downloads.value[packageName]
                ?: run {
                    val app =
                        try {
                            installedAppsRepository.getAppByPackage(packageName)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Logger.e(e) { "Orchestrator: getAppByPackage failed" }
                            null
                        }
                    val filePath = app?.pendingInstallFilePath ?: return null
                    val ext = filePath.substringAfterLast('.', "").lowercase()
                    return runStandaloneInstall(packageName, filePath, ext, savedDigest = app.pendingInstallAssetDigest)
                }

        if (entry.stage != DownloadStage.AwaitingInstall) return null
        val filePath = entry.filePath ?: return null
        val ext = entry.assetName.substringAfterLast('.', "").lowercase()
        return runStandaloneInstall(packageName, filePath, ext, entry)
    }

    private suspend fun runStandaloneInstall(
        packageName: String,
        filePath: String,
        ext: String,
        entry: OrchestratedDownload? = null,
        savedDigest: String? = null,
    ): InstallOutcome? {
        val entryId = entry?.id
        if (!claimForInstall(packageName, entryId)) return null
        var delegated = false
        return try {
            if (!prepareStandaloneInstall(packageName, filePath, ext, entry, savedDigest)) return null
            val outcome = installer.installWithDigest(filePath, ext, entry?.assetDigest)
            delegated = outcome == InstallOutcome.DELEGATED_TO_SYSTEM
            adoptUntrackedDownload(entry, filePath, outcome)
            finishStandaloneInstall(packageName, entryId, outcome)
            outcome
        } catch (e: CancellationException) {
            if (!delegated) systemInstallSerializer.markCompleted(packageName)
            throw e
        } catch (t: Throwable) {
            if (!delegated) systemInstallSerializer.markCompleted(packageName)
            Logger.e(t) { "Orchestrator: standalone install failed for $packageName" }
            if (entryId != null) recordInstallError(packageName, t, entryId)
            null
        }
    }

    private suspend fun claimForInstall(
        packageName: String,
        entryId: String?,
    ): Boolean {
        return stateMutex.withLock {
            val current = _downloads.value[packageName]
            if (current?.id != entryId || (current != null && current.stage != DownloadStage.AwaitingInstall)) {
                return@withLock false
            }
            if (current != null) {
                _downloads.update { it + (packageName to current.copy(stage = DownloadStage.Installing, errorMessage = null)) }
            }
            true
        }
    }

    private suspend fun prepareStandaloneInstall(
        packageName: String,
        filePath: String,
        ext: String,
        entry: OrchestratedDownload?,
        savedDigest: String?,
    ): Boolean {
        val entryId = entry?.id
        val expected = entry?.assetDigest ?: entry?.parkedFileDigest ?: savedDigest
        val mismatch = expected != null && digestVerifier.verify(filePath, expected) != null
        if (mismatch) {
            if (entryId != null) markFailed(packageName, "Checksum mismatch", onlyId = entryId)
            return false
        }
        installer.ensurePermissionsOrThrow(ext)
        systemInstallSerializer.awaitFreeAndMarkPending(packageName, timeoutMs = 0L)
        val replaced = entryId != null && _downloads.value[packageName]?.id != entryId
        if (replaced) {
            systemInstallSerializer.markCompleted(packageName)
            return false
        }
        // 等待其他安装任务期间，待安装文件可能已被替换。不要把本机摘要当成发布方摘要。
        if (expected != null && digestVerifier.verify(filePath, expected) != null) {
            systemInstallSerializer.markCompleted(packageName)
            if (entryId != null) markFailed(packageName, "Checksum mismatch", onlyId = entryId)
            return false
        }
        return true
    }

    private suspend fun finishStandaloneInstall(
        packageName: String,
        entryId: String?,
        outcome: InstallOutcome,
    ) {
        when (outcome) {
            InstallOutcome.COMPLETED -> {
                systemInstallSerializer.markCompleted(packageName)
                clearPendingInstallPath(packageName)
                pendingInstallNotifier.clearPending(packageName)
                if (entryId != null) {
                    updateEntry(packageName, onlyId = entryId) { it.copy(stage = DownloadStage.Completed) }
                }
            }

            InstallOutcome.DELEGATED_TO_SYSTEM -> {
                if (entryId != null) {
                    updateEntry(packageName, onlyId = entryId) {
                        it.copy(stage = DownloadStage.Completed, installOutcome = outcome)
                    }
                }
            }
        }
    }

    private suspend fun clearPendingInstallPath(packageName: String) {
        try {
            installedAppsRepository.setPendingInstallFilePath(packageName, null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e) { "Orchestrator: failed to clear pending install path post-install" }
        }
    }

    private suspend fun adoptUntrackedDownload(
        entry: OrchestratedDownload?,
        filePath: String,
        outcome: InstallOutcome,
    ) {
        if (entry == null) return
        try {
            val repoId = entry.repoId ?: return
            val apkInfo =
                try {
                    installer.getApkInfoExtractor().extractPackageInfo(filePath)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e) { "Orchestrator: could not read ${entry.assetName} for adoption" }
                    null
                } ?: return
            val packageName = apkInfo.packageName
            if (installedAppsRepository.getAppByPackage(packageName) != null) return
            val isPending = outcome != InstallOutcome.COMPLETED
            val now = Clock.System.now().toEpochMilliseconds()
            installedAppsRepository.saveInstalledApp(
                InstalledApp(
                    packageName = packageName,
                    repoId = repoId,
                    repoName = entry.repoName,
                    repoOwner = entry.repoOwner,
                    repoOwnerAvatarUrl = entry.repoOwnerAvatarUrl ?: "",
                    repoDescription = entry.repoDescription,
                    primaryLanguage = null,
                    repoUrl = "https://${entry.sourceHost ?: "github.com"}/${entry.repoOwner}/${entry.repoName}",
                    installedVersion = entry.releaseTag,
                    installedAssetName = entry.assetName,
                    installedAssetUrl = entry.downloadUrl,
                    latestVersion = null,
                    latestAssetName = null,
                    latestAssetUrl = null,
                    latestAssetSize = null,
                    appName = entry.displayAppName,
                    installSource = InstallSource.THIS_APP,
                    installedAt = now,
                    lastCheckedAt = now,
                    lastUpdatedAt = now,
                    isUpdateAvailable = false,
                    signingFingerprint = apkInfo.signingFingerprint,
                    releaseNotes = "",
                    systemArchitecture = installer.detectSystemArchitecture().name,
                    fileExtension = entry.assetName.substringAfterLast('.', ""),
                    isPendingInstall = isPending,
                    installedVersionName = apkInfo.versionName,
                    installedVersionCode = apkInfo.versionCode,
                    installedAssetId = entry.assetId.takeIf { it > 0L },
                    installedAssetDigest = entry.assetDigest,
                    pendingInstallFilePath = filePath.takeIf { isPending },
                    pendingInstallVersion = entry.releaseTag.takeIf { isPending },
                    pendingInstallAssetName = entry.assetName.takeIf { isPending },
                    sourceHost = entry.sourceHost,
                ),
            )
            Logger.i { "Orchestrator: adopted $packageName into the library (pending=$isPending)" }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Logger.w(t) { "Orchestrator: failed to adopt ${entry.packageName}" }
        }
    }

    override fun dismiss(packageName: String) {
        _downloads.update { it - packageName }
    }

    private suspend fun updateEntry(
        packageName: String,
        onlyId: String? = null,
        transform: (OrchestratedDownload) -> OrchestratedDownload,
    ) {
        stateMutex.withLock {
            _downloads.update { state ->
                val current = state[packageName] ?: return@update state
                if (onlyId != null && current.id != onlyId) return@update state
                state + (packageName to transform(current))
            }
        }
    }

    private suspend fun recordInstallError(packageName: String, error: Throwable, onlyId: String? = null) {
        if (error !is zed.rainxch.core.domain.system.WindowsLaunchFailure) {
            markFailed(packageName, error.message, onlyId)
            return
        }
        stateMutex.withLock {
            val entry = _downloads.value[packageName] ?: return@withLock
            if (entry.stage != DownloadStage.Installing || (onlyId != null && entry.id != onlyId)) return@withLock
            _downloads.update {
                it + (packageName to entry.copy(
                    stage = DownloadStage.AwaitingInstall,
                    parkedFileDigest = error.reviewedDigest,
                    errorMessage = error.message,
                ))
            }
        }
    }

    private suspend fun markFailed(
        packageName: String,
        message: String?,
        onlyId: String? = null,
    ) {
        stateMutex.withLock {
            _downloads.update { state ->
                val current = state[packageName] ?: return@update state
                if (onlyId != null && current.id != onlyId) return@update state
                state + (packageName to current.copy(stage = DownloadStage.Failed, errorMessage = message))
            }
        }
    }

    private fun generateId(): String = Random.nextLong().toULong().toString(36) + Random.nextLong().toULong().toString(36)
}

private val InstallPolicy.priority: Int
    get() =
        when (this) {
            InstallPolicy.DeferUntilUserAction -> 0
            InstallPolicy.InstallWhileForeground -> 1
            InstallPolicy.AlwaysInstall -> 2
        }
