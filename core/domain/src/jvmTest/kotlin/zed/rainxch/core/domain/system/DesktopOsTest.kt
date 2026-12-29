package zed.rainxch.core.domain.system

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopOsTest {
    @Test
    fun darwinDoesNotEnableWindowsCommands() {
        for (name in listOf("Darwin", "Mac OS X", "macOS", "Linux")) assertFalse(DesktopOs.windowsName(name))
        for (name in listOf("Windows 11", "windows 10", "Windows Server 2022")) assertTrue(DesktopOs.windowsName(name))
    }
}
