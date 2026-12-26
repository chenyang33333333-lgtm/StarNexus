package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.external.WinGetInstall.Hooks
import zed.rainxch.core.data.services.external.WinGetInstall.Result
import kotlin.test.Test
import kotlin.test.assertEquals

class WinGetInstallTest {
    private val source = requireNotNull(WindowsSource.parse("winget:Vendor.Tool"))
    private val report = WinGetReview.Report(source.identifier, "2.0", "details", null)

    @Test
    fun deniesWithoutApprovalOrOnChangedReview() = runBlocking {
        for (approve in listOf(false, true)) {
            val result =
                WinGetInstall.perform(
                    source,
                    report,
                    Hooks(
                        { approve },
                        {
                            check(approve)
                            report.copy(details = "changed")
                        },
                        { error("unexpected") },
                        { error("unexpected") },
                    ),
                )
            assertEquals(Result.BLOCKED, result)
        }
    }

    @Test
    fun skipsKnownInstall() = runBlocking {
        val result = WinGetInstall.perform(
                source,
                report.copy(installed = "1.0"),
                Hooks({ error("unexpected") }, { report }, { error("unexpected") }, { error("unexpected") }),
            )
        assertEquals(Result.BLOCKED, result)
    }

    @Test
    fun pinsSourceAndRequiresPostCheck() = runBlocking {
        for (version in listOf("2.0", "1.0", null)) {
            val result =
                WinGetInstall.perform(
                    source,
                    report,
                    Hooks({ true }, { report }, { args ->
                        assertEquals(
                            listOf("install", "--id", "Vendor.Tool", "--exact", "--source", "winget",
                                "--disable-interactivity", "--version", "2.0", "--no-upgrade"),
                            args,
                        )
                        0
                    }) { version },
                )
            assertEquals(if (version == "2.0") Result.VERIFIED else Result.UNVERIFIED, result)
        }
    }

    @Test
    fun unsuccessfulOrTimedOutIsNotSuccess() = runBlocking {
        for (exit in listOf(1, null)) {
            val result = WinGetInstall.perform(
                    source,
                    report,
                    Hooks({ true }, { report }, { exit }, { error("unexpected") }),
                )
            assertEquals(if (exit == null) Result.UNVERIFIED else Result.FAILED, result)
        }
    }
}
