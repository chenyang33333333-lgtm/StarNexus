package zed.rainxch.core.domain.model.repository

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RunnabilityTest {
    @Test
    fun aMatchingAssetMeansReadyWithThePrimaryAssetPreferred() {
        val ready = Runnability.assess(true, listOf("app-x86_64.msi"), 3, true, "app-x86_64.msi")
        assertEquals(Runnability.Status.READY, ready.status)
        assertEquals("app-x86_64.msi", ready.assetName)
        assertNull(ready.reason)

        val fallback = Runnability.assess(true, listOf("app-arm64.msi"), 1, true, null)
        assertEquals("app-arm64.msi", fallback.assetName)
    }

    @Test
    fun stalePrimaryAndPortableAreNeverPresentedAsInstallers() {
        val zip = "app-win-x64-portable.zip"
        val ready = Runnability.assess(true, listOf("app-x64.exe"), 2, true, "old.exe", zip)
        assertEquals("app-x64.exe", ready.assetName)
        assertNull(ready.portableName)
        val portable = Runnability.assess(true, emptyList(), 1, true, null, zip)
        assertEquals(Runnability.Status.NO_MATCH, portable.status)
        assertNull(portable.assetName)
        assertNull(portable.reason)
        assertEquals(zip, portable.portableName)
    }

    @Test
    fun noReleaseMeansUnknown() {
        val verdict = Runnability.assess(false, emptyList(), 5, true, null)
        assertEquals(Runnability.Status.UNKNOWN, verdict.status)
        assertNull(verdict.assetName)
        assertNull(verdict.reason)
    }

    @Test
    fun aReleaseWithoutThisPlatformIsAPlatformMismatch() {
        val verdict = Runnability.assess(true, emptyList(), 4, false, null)
        assertEquals(Runnability.Status.NO_MATCH, verdict.status)
        assertEquals(Runnability.Reason.PLATFORM, verdict.reason)
        assertNull(verdict.assetName)
    }

    @Test
    fun assetsThatExistButDoNotFitAreAnArchitectureMismatch() {
        val verdict = Runnability.assess(true, emptyList(), 2, true, null)
        assertEquals(Runnability.Status.NO_MATCH, verdict.status)
        assertEquals(Runnability.Reason.ARCHITECTURE, verdict.reason)
    }

    @Test
    fun noAssetsAndNoEvidenceStayUnknown() {
        assertEquals(Runnability.Status.UNKNOWN, Runnability.assess(true, emptyList(), 0, null, null).status)
        assertEquals(Runnability.Status.UNKNOWN, Runnability.assess(true, emptyList(), 0, true, null).status)
    }
}
