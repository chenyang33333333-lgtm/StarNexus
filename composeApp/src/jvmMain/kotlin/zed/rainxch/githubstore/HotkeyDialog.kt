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
import java.awt.GridLayout
import java.awt.Window
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel

internal suspend fun editGlobalHotkey(
    owner: Window?,
    current: HotkeyPreference,
): HotkeyPreference? =
    withContext(Dispatchers.Main) {
        val enabled = JCheckBox(getString(Res.string.hotkey_enabled), current.enabled)
        val combos = (GlobalHotkey.PRESETS + current.combo).distinct().map { it.serialize() }.toTypedArray()
        val combo = JComboBox(combos).apply { selectedItem = current.combo.serialize() }
        val panel = JPanel(GridLayout(0, 1, 0, 8))
        panel.add(enabled)
        panel.add(combo)
        panel.add(JLabel(getString(Res.string.hotkey_hint)))
        val result =
            JOptionPane.showConfirmDialog(
                owner,
                panel,
                getString(Res.string.hotkey_title),
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,
            )
        if (result != JOptionPane.OK_OPTION) return@withContext null
        val selected = GlobalHotkey.parse(combo.selectedItem as? String) ?: return@withContext null
        HotkeyPreference(enabled.isSelected, selected)
    }

internal suspend fun showHotkeyConflict(
    owner: Window?,
    combo: GlobalHotkey,
) = withContext(Dispatchers.Main) {
    JOptionPane.showMessageDialog(
        owner,
        getString(Res.string.hotkey_conflict, combo.serialize()),
        getString(Res.string.hotkey_title),
        JOptionPane.WARNING_MESSAGE,
    )
}
