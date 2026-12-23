package zed.rainxch.core.data.services.external

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class WinGetReviewTest {
    private val source = requireNotNull(WindowsSource.parse("winget:Vendor.Tool"))
    private val header = "Name ID Version Source\n----------------------\n"

    @Test
    fun checksPinnedCatalogAndLocalVersion() = runBlocking {
        val calls = mutableListOf<List<String>>()
        val result = WinGetReview.inspect(source, { listOf(FederatedSearch.Hit(it, "Tool  2.0")) }) {
            calls.add(it)
            if (it.first() == "show") "Tool" else header + "Some Tool Vendor.Tool 1.1 winget"
        }
        assertEquals("1.1", result.installed)
        assertEquals(source.arguments() + listOf("--version", "2.0"), calls.first())
        assertEquals(listOf("list") + source.arguments().drop(1), calls.last())
    }

    @Test
    fun ambiguousOrMissingRowsStayUnknown() {
        val row = "Tool Vendor.Tool 1.0"
        for (body in listOf(row, header + row + "\n" + row, header + "Tool Vendor.ToolBeta 1.0", header + "Tool Vendor.Tool Unknown")) {
            assertNull(WinGetReview.installedVersion(source.identifier, body))
        }
    }

    @Test
    fun rejectsUntrustedVersionBeforeReadingDetails() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            WinGetReview.inspect(source, { listOf(FederatedSearch.Hit(it, "Tool --1")) }) { error("unexpected") }
        }
        Unit
    }
}
