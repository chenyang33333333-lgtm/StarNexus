package zed.rainxch.githubstore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.HotkeyPreference
import zed.rainxch.core.domain.system.GlobalHotkey
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.hotkey_conflict
import zed.rainxch.githubstore.core.presentation.res.hotkey_enabled
import zed.rainxch.githubstore.core.presentation.res.hotkey_hint
import zed.rainxch.githubstore.core.presentation.res.hotkey_title
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.sn_apply

internal suspend fun editGlobalHotkey(current: HotkeyPreference): HotkeyPreference? =
    withContext(Dispatchers.Main) {
        val combos = (GlobalHotkey.PRESETS + current.combo).distinct()
        var index by mutableStateOf(combos.indexOf(current.combo))
        var enabled by mutableStateOf(current.enabled)
        val label = getString(Res.string.hotkey_enabled)
        val hint = getString(Res.string.hotkey_hint)
        val buttons = listOf(getString(Res.string.win_cancel), getString(Res.string.sn_apply))
        val choice = ToolSheets.show(getString(Res.string.hotkey_title), buttons) {
            ToolNote(hint)
            ToolChoices(listOf(label), { enabled }) { enabled = !enabled }
            ToolChoices(combos.map { it.serialize() }, { it == index }, { enabled }) { index = it }
        }
        if (choice == 1) HotkeyPreference(enabled, combos[index]) else null
    }

internal suspend fun showHotkeyConflict(combo: GlobalHotkey) {
    ToolSheets.notice(getString(Res.string.hotkey_conflict, combo.serialize()), getString(Res.string.hotkey_title))
}
