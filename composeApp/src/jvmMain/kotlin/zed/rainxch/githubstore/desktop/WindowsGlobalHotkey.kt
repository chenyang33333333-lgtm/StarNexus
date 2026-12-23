package zed.rainxch.githubstore.desktop

import com.sun.jna.Native
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinUser
import zed.rainxch.core.domain.system.DesktopOs
import zed.rainxch.core.domain.system.GlobalHotkey
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class WindowsGlobalHotkey(
    private val onTrigger: () -> Unit,
) {
    enum class HotkeyResult { OK, BUSY, FAILED }

    private val threadId = AtomicInteger(0)

    @Volatile
    private var active = false

    val isActive: Boolean get() = active

    fun register(hotkey: GlobalHotkey): HotkeyResult {
        unregister()
        if (!DesktopOs.isWindows) return HotkeyResult.FAILED
        val outcome = CompletableFuture<HotkeyResult>()
        val worker =
            Thread(
                {
                    val user32 = User32.INSTANCE
                    threadId.set(Kernel32.INSTANCE.GetCurrentThreadId())
                    val registered = user32.RegisterHotKey(null, HOTKEY_ID, hotkey.modifiersMask(), hotkey.virtualKey)
                    if (!registered) {
                        val error = Native.getLastError()
                        threadId.set(0)
                        outcome.complete(if (error == ERROR_HOTKEY_ALREADY_REGISTERED) HotkeyResult.BUSY else HotkeyResult.FAILED)
                        return@Thread
                    }
                    active = true
                    outcome.complete(HotkeyResult.OK)
                    val message = WinUser.MSG()
                    while (user32.GetMessage(message, null, 0, 0) > 0) {
                        if (message.message == WM_HOTKEY) onTrigger()
                    }
                    user32.UnregisterHotKey(null, HOTKEY_ID)
                    threadId.set(0)
                    active = false
                },
                "zentra-global-hotkey",
            )
        worker.isDaemon = true
        worker.start()
        return runCatching { outcome.get(REGISTER_TIMEOUT_SECONDS, TimeUnit.SECONDS) }.getOrDefault(HotkeyResult.FAILED)
    }

    fun unregister() {
        val id = threadId.getAndSet(0)
        if (id != 0) {
            runCatching { User32.INSTANCE.PostThreadMessage(id, WM_QUIT, null, null) }
        }
        active = false
    }

    private companion object {
        const val HOTKEY_ID = 0x5A54
        const val WM_HOTKEY = 0x0312
        const val WM_QUIT = 0x0012
        const val ERROR_HOTKEY_ALREADY_REGISTERED = 1409
        const val REGISTER_TIMEOUT_SECONDS = 5L
    }
}
