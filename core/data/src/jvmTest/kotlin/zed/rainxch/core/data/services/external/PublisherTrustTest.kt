package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import zed.rainxch.core.data.services.WindowsPackageReview
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PublisherTrustTest {
    private val fingerprint = "A".repeat(64)
    private val other = "B".repeat(64)
    private val record = PublisherRecord(fingerprint, "CN=Example")
    private val digest = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test
    fun aVerdictNeverClaimsTrustWithoutEvidence() {
        assertEquals(PublisherTrust.Verdict.UNSIGNED, PublisherTrust.judge(null, "NotSigned", null, null))
        assertEquals(PublisherTrust.Verdict.INVALID, PublisherTrust.judge(null, "HashMismatch", fingerprint, "CN=Example"))
        assertEquals(PublisherTrust.Verdict.UNKNOWN, PublisherTrust.judge(null, "Valid", null, "CN=Example"))
        assertEquals(PublisherTrust.Verdict.UNKNOWN, PublisherTrust.judge(null, "Valid", "not-a-fingerprint", "CN=Example"))
        assertEquals(PublisherTrust.Verdict.FIRST_SEEN, PublisherTrust.judge(null, "Valid", fingerprint, "CN=Example"))
        assertEquals(PublisherTrust.Verdict.MATCH, PublisherTrust.judge(record, "Valid", fingerprint.lowercase(), "CN=Example"))
        assertEquals(PublisherTrust.Verdict.CHANGED, PublisherTrust.judge(record, "Valid", other, "CN=Other"))
        assertTrue(PublisherTrust.blocks(PublisherTrust.Verdict.CHANGED))
        assertFalse(PublisherTrust.blocks(PublisherTrust.Verdict.FIRST_SEEN))
    }

    @Test
    fun theLedgerRoundTripsAndRefusesASilentPublisherChange() {
        withLedger { ledger, file ->
            assertNull(ledger.find("github:owner/tool"))
            ledger.remember("github:owner/tool", record)
            assertEquals(record, ledger.find("GitHub:Owner/Tool"))
            assertEquals(mapOf("github:owner/tool" to record), ledger.entries())

            assertFailsWith<IllegalArgumentException> {
                ledger.remember("github:owner/tool", PublisherRecord(other, "CN=Other"))
            }
            assertEquals(record, PublisherLedger(file).find("github:owner/tool"), "the refusal must not rewrite the ledger")

            ledger.forget("github:owner/tool")
            assertNull(ledger.find("github:owner/tool"))
            assertFailsWith<IllegalArgumentException> { ledger.remember("not a source", record) }
        }
    }

    @Test
    fun forgettingOneSourceKeepsTheOthersAndAllowsANewCertificate() {
        withLedger { ledger, _ ->
            val replacement = PublisherRecord(other, "CN=Tool")
            ledger.remember("github:owner/tool", record)
            ledger.remember("github:owner/other", PublisherRecord(other, "CN=Other"))

            ledger.forget("GitHub:Owner/Tool")

            assertEquals(mapOf("github:owner/other" to PublisherRecord(other, "CN=Other")), ledger.entries())
            assertFailsWith<IllegalArgumentException> { ledger.forget("github:owner/tool") }
            ledger.remember("github:owner/tool", replacement)
            assertEquals(PublisherTrust.Verdict.MATCH, PublisherTrust.judge(ledger.find("github:owner/tool"), "Valid", other, "CN=Tool"))
        }
    }

    @Test
    fun aDamagedOrUnrecognisedLedgerIsRejected() {
        withLedger { _, file ->
            file.writeText("Zentra-Publishers/1\ngithub:owner/tool\t$fingerprint\tCN=Example\n")
            assertEquals(record, PublisherLedger(file).find("github:owner/tool"))

            file.writeText("something else\n")
            assertFailsWith<IllegalArgumentException> { PublisherLedger(file).entries() }

            file.writeText("Zentra-Publishers/1\ngithub:owner/tool\tshort\tCN=Example\n")
            assertFailsWith<IllegalArgumentException> { PublisherLedger(file).entries() }
        }
    }

    @Test
    fun theReviewBlocksAChangedCertificateEvenAfterApproval() =
        runBlocking {
            withPackage { file ->
                val blocked =
                    WindowsPackageReview.check(file, digest, { listOf("Valid", "CN=Other", other) }, recorded = record) {
                        it.verdict == PublisherTrust.Verdict.CHANGED
                    }
                assertFalse(blocked, "a changed certificate must be refused even when the caller approves")
            }
        }

    @Test
    fun theReviewAcceptsAMatchingCertificateAndFlagsTheFirstOne() =
        runBlocking {
            withPackage { file ->
                assertTrue(
                    WindowsPackageReview.check(file, digest, { listOf("Valid", "CN=Example", fingerprint) }, recorded = record) {
                        it.verdict == PublisherTrust.Verdict.MATCH && it.allowed
                    },
                )
                assertTrue(
                    WindowsPackageReview.check(file, digest, { listOf("Valid", "CN=Example", fingerprint) }) {
                        it.verdict == PublisherTrust.Verdict.FIRST_SEEN && it.allowed && it.firstSeen
                    },
                )
            }
        }

    @Test
    fun theReviewStaysUnknownWithoutAFingerprint() =
        runBlocking {
            withPackage { file ->
                val accepted =
                    WindowsPackageReview.check(file, digest, { listOf("Valid", "CN=Example") }) {
                        it.verdict == PublisherTrust.Verdict.UNKNOWN && it.allowed
                    }
                assertTrue(accepted)
            }
        }

    @Test
    fun theLedgerIsWrittenAsPlainTextUnderItsOwnHeader() {
        withLedger { ledger, file ->
            ledger.remember("codeberg:owner/tool", record)
            assertEquals(
                listOf("Zentra-Publishers/1", "codeberg:owner/tool\t$fingerprint\tCN=Example"),
                file.readLines(),
            )
        }
    }

    private fun withLedger(block: (PublisherLedger, File) -> Unit) {
        val dir = Files.createTempDirectory("zentra-publishers").toFile()
        val file = File(dir, "publishers-v1.tsv")
        try {
            block(PublisherLedger(file), file)
        } finally {
            file.delete()
            dir.delete()
        }
    }

    private suspend fun withPackage(block: suspend (File) -> Unit) {
        val dir = Files.createTempDirectory("zentra-review").toFile()
        val file = File(dir, "tool.exe")
        try {
            file.writeText("abc")
            block(file)
        } finally {
            file.delete()
            dir.delete()
        }
    }
}
