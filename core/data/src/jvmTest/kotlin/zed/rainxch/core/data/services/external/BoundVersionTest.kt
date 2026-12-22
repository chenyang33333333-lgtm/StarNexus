package zed.rainxch.core.data.services.external

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BoundVersionTest {
    private val row = "Tools | github:org/app | winget:Vendor.App"
    private val primary = requireNotNull(WindowsSource.parse("github:org/app"))
    private val bindings = mapOf("a" to "GitHub:Org/App")

    private fun compare(local: String, tag: String): BoundVersion {
        val app = WindowsInventory("a", "Tool", local, "Example")
        return BoundVersion.compare(row, primary, bindings, mapOf("a" to app), tag)
    }

    @Test
    fun savedOrDraftAliasBlocksFreshInstallAfterBindingChanges() {
        val external = mapOf("a" to "winget:Vendor.App")
        assertTrue(BoundVersion.alreadyBound("org/app", row, external, emptyList()))
        assertTrue(BoundVersion.alreadyBound("Org/App", null, external, listOf(row)))
        assertTrue(BoundVersion.alreadyBound("org/app", null, bindings, emptyList()))
        assertFalse(BoundVersion.alreadyBound("other/app", null, external, listOf(row)))
    }

    @Test
    fun versionComparisonUsesNumericOrdering() {
        assertEquals(BoundVersion.UPDATE, compare("1.9.0", "v1.10.0"))
        assertEquals(BoundVersion.CURRENT, compare("1.9.0", "v1.9.0"))
        assertEquals(BoundVersion.NEWER_LOCAL, compare("2.0", "v1.10.0"))
    }

    @Test
    fun ambiguousVersionsAreNotGuessed() {
        for (tag in listOf("", "nightly", "stable-2.1", "v2.0-beta", "1.0.0+abc")) {
            assertEquals(BoundVersion.UNKNOWN, compare("1.0", tag))
        }
    }

    @Test
    fun distinguishesOptOutMissingAndUnbound() {
        assertEquals(BoundVersion.NOT_CHECKED, BoundVersion.compare(row, primary, bindings, null, "2.0"))
        assertEquals(BoundVersion.MISSING, BoundVersion.compare(row, primary, bindings, emptyMap(), "2.0"))
        assertEquals(BoundVersion.UNBOUND, BoundVersion.compare(row, primary, emptyMap(), null, "2.0"))
    }

    @Test
    fun aliasesNeverInheritVersionAuthority() {
        val other = requireNotNull(WindowsSource.parse("winget:Vendor.App"))
        assertEquals(BoundVersion.ALTERNATE, BoundVersion.compare(row, other, bindings, null, "2.0"))
        val conflict = bindings + ("b" to other.key)
        assertEquals(BoundVersion.UNKNOWN, BoundVersion.compare(row, primary, conflict, null, "2.0"))
    }
}
