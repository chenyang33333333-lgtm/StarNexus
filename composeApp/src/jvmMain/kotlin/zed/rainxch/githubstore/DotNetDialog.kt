package zed.rainxch.githubstore

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import zed.rainxch.core.data.services.external.DotNetRequirements
import zed.rainxch.core.data.services.external.RuntimeCatalog
import zed.rainxch.core.data.services.external.WindowsInventory
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.win_cancel
import zed.rainxch.githubstore.core.presentation.res.win_lookup_failed
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_none
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_notice
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_query
import zed.rainxch.githubstore.core.presentation.res.zentra_list_add
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_check
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_invalid
import zed.rainxch.githubstore.core.presentation.res.zentra_dotnet_note
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_unknown
import java.awt.Window
import javax.swing.JComboBox
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.filechooser.FileNameExtensionFilter

internal suspend fun Window.compareDotNet(apps: List<WindowsInventory>) {
    val title = getString(Res.string.zentra_dotnet_check)
    val chooser = JFileChooser().apply {
        dialogTitle = title
        fileFilter = FileNameExtensionFilter("*.runtimeconfig.json", "json")
        isAcceptAllFileFilterUsed = false
    }
    if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return
    val file = chooser.selectedFile.toPath()
    val rows = try {
        withContext(Dispatchers.IO) { DotNetRequirements.compare(file, apps) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        JOptionPane.showMessageDialog(this, getString(Res.string.zentra_dotnet_invalid), title, JOptionPane.ERROR_MESSAGE)
        return
    }
    val unknown = getString(Res.string.zentra_runtime_unknown)
    val report = rows.joinToString("\n\n") { match ->
        val names = match.candidates.joinToString("\n") { it.label }.ifEmpty { unknown }
        "${match.framework}  ${match.version}\n$names"
    }
    val text = JTextArea("$file\n\n$report", 15, 64).apply {
        isEditable = false
        caretPosition = 0
    }
    val summary = arrayOf(getString(Res.string.zentra_dotnet_note), JScrollPane(text))
    val candidates = rows.mapNotNull { match -> RuntimeCatalog.suggestedId(match)?.let { it to match } }.toMap()
    if (candidates.isEmpty()) {
        JOptionPane.showMessageDialog(this, summary, title, JOptionPane.PLAIN_MESSAGE)
        return
    }
    val selector = JComboBox(candidates.keys.toTypedArray())
    val cancel = getString(Res.string.win_cancel)
    val actions = arrayOf(cancel, getString(Res.string.zentra_dotnet_query))
    while (true) {
        val choice = JOptionPane.showOptionDialog(
            this, arrayOf(*summary, selector), title, JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, actions, cancel,
        )
        if (choice != 1) return
        val match = candidates.getValue(selector.selectedItem as String)
        val project = try {
            RuntimeCatalog.resolve(match)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            JOptionPane.showMessageDialog(this, getString(Res.string.win_lookup_failed))
            continue
        }
        if (project == null) {
            JOptionPane.showMessageDialog(this, getString(Res.string.zentra_dotnet_none))
            continue
        }
        val details = JTextArea(project.path + "\n" + project.description, 3, 60).apply { isEditable = false }
        val prompt = arrayOf(getString(Res.string.zentra_dotnet_notice), JScrollPane(details))
        val options = arrayOf(cancel, getString(Res.string.zentra_list_add))
        val action = JOptionPane.showOptionDialog(
            this, prompt, title, JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, cancel,
        )
        if (action == 1) addSearchProjects(listOf(project))
    }
}
