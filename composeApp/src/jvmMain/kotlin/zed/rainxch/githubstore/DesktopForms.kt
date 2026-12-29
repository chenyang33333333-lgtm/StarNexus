package zed.rainxch.githubstore

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.getString
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.app_name
import zed.rainxch.githubstore.core.presentation.res.close
import zed.rainxch.githubstore.core.presentation.res.rate_limit_ok
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.ListSelectionModel
import javax.swing.text.JTextComponent

// 沿用工具的表单数据和校验，窗口、输入与选择均由主题弹层绘制。
internal object DesktopForms {
    const val OK = 0

    suspend fun note(content: Any?, title: String? = null) {
        ToolSheets.show(title ?: getString(Res.string.app_name), listOf(getString(Res.string.close))) {
            Body(content)
        }
    }

    suspend fun confirm(content: Any?, title: String): Int {
        val buttons = listOf(getString(Res.string.win_cancel), getString(Res.string.rate_limit_ok))
        val answer = ToolSheets.show(title, buttons) { Body(content) }
        return confirmationResult(answer)
    }

    internal fun confirmationResult(answer: Int): Int {
        return if (answer == 1) OK else -1
    }

    suspend fun options(content: Any?, title: String, choices: Array<out String>, cancelLast: Boolean = false): Int {
        val indices = choices.indices.toMutableList()
        if (cancelLast) indices.add(0, indices.removeAt(indices.lastIndex))
        val answer = ToolSheets.interactive(title, indices.map { choices[it] }, dismiss = -1) { Body(content) }
        return indices.getOrNull(answer) ?: -1
    }

    suspend fun input(prompt: String, initial: String? = null): String? {
        val field = JTextField(initial.orEmpty())
        return if (confirm(arrayOf(prompt, field), getString(Res.string.app_name)) == OK) field.text else null
    }

    suspend fun pick(prompt: String, title: String, urls: Array<String>): String? {
        val list = JList(urls).apply {
            selectionMode = ListSelectionModel.SINGLE_SELECTION
            selectedIndex = 0
        }
        return if (confirm(arrayOf(prompt, list), title) == OK) list.selectedValue else null
    }

    @Composable
    internal fun Body(content: Any?) {
        var revision by remember { mutableIntStateOf(0) }
        Field(content, revision) { revision++ }
    }

    @Composable
    private fun Field(value: Any?, revision: Int, refresh: () -> Unit) {
        when (value) {
            null -> Unit
            is Array<*> -> value.forEach { Field(it, revision, refresh) }
            is JScrollPane -> Field(value.viewport.view, revision, refresh)
            is JPanel -> {
                val children = remember(value) { value.components.toList() }
                if (children.size > 8) {
                    ToolList(340.dp, 10.dp) {
                        items(children) { Field(it, revision, refresh) }
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        children.forEach { Field(it, revision, refresh) }
                    }
                }
            }
            is JLabel -> ToolNote(value.text.orEmpty())
            is JButton -> OutlinedButton(enabled = value.isEnabled, onClick = { value.doClick(0); refresh() }) {
                Text(value.text.orEmpty())
            }
            is JCheckBox -> {
                val label = value.text.orEmpty()
                val checked = value.isSelected
                val enabled = value.isEnabled
                ToolChoices(listOf(label), { checked }, { enabled }) {
                    value.isSelected = !value.isSelected
                    refresh()
                }
            }
            is JComboBox<*> -> {
                val choices = remember(value) { List(value.itemCount) { value.getItemAt(it).toString() } }
                if (value.isEditable) {
                    var text by remember(value) { mutableStateOf(value.editor.item?.toString().orEmpty()) }
                    OutlinedTextField(text, { text = it; value.editor.item = it }, singleLine = true, enabled = value.isEnabled, modifier = Modifier.fillMaxWidth())
                    ToolChoices(choices, { choices[it] == text }, { value.isEnabled }) {
                        text = choices[it]
                        value.editor.item = text
                    }
                } else {
                    val selected = value.selectedIndex
                    ToolChoices(choices, { it == selected }, { value.isEnabled }) {
                        value.selectedIndex = it
                        refresh()
                    }
                }
            }
            is JList<*> -> {
                val model = value.model
                val rows = remember(model) { List(model.size) { model.getElementAt(it).toString() } }
                val selected = value.selectedIndices.toSet()
                key(model) {
                    ToolResults(rows, selected, enabled = { value.isEnabled }) { index ->
                        if (value.selectionMode == ListSelectionModel.SINGLE_SELECTION) {
                            value.selectedIndex = index
                        } else if (value.isSelectedIndex(index)) {
                            value.removeSelectionInterval(index, index)
                        } else {
                            value.addSelectionInterval(index, index)
                        }
                        refresh()
                    }
                }
            }
            is JTextComponent -> {
                if (!value.isEditable) {
                    ToolPreview(value.text)
                } else {
                    var text by remember(value) { mutableStateOf(value.text) }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it; value.text = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = value.isEnabled,
                        singleLine = value is JTextField,
                        minLines = if (value is JTextArea) 5 else 1,
                        maxLines = if (value is JTextArea) 10 else 1,
                    )
                }
            }
            else -> ToolPreview(value.toString())
        }
    }
}
