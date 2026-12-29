package zed.rainxch.githubstore

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.ui.Alignment
import zed.rainxch.core.presentation.locals.LocalScrollbarEnabled
import zed.rainxch.core.presentation.components.surfaces.LocalGlassMode
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.getString
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.close
import zed.rainxch.githubstore.core.presentation.res.app_name
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import zed.rainxch.core.presentation.components.overlays.KomiSheet
import zed.rainxch.core.presentation.components.overlays.KomiSheetPlacement

internal object ToolSheets {
    suspend fun notice(message: String, title: String? = null) {
        show(title ?: getString(Res.string.app_name), listOf(getString(Res.string.close))) { ToolPreview(message) }
    }

    private class Form(
        val title: String,
        val actions: List<String>,
        val dismiss: Int,
        val maxWidth: Dp,
        val enabled: (Int) -> Boolean,
        val body: @Composable ColumnScope.() -> Unit,
    ) {
        val answer = CompletableDeferred<Int>()
    }

    private val lock = Mutex()
    private var active by mutableStateOf<Form?>(null)
    val busy get() = active != null

    suspend fun show(
        title: String,
        actions: List<String>,
        enabled: (Int) -> Boolean = { true },
        body: @Composable ColumnScope.() -> Unit,
    ): Int = interactive(title, actions, enabled) { body() }

    suspend fun interactive(
        title: String,
        actions: List<String>,
        enabled: (Int) -> Boolean = { true },
        dismiss: Int = 0,
        maxWidth: Dp = 620.dp,
        body: @Composable ColumnScope.((Int) -> Unit) -> Unit,
    ): Int = lock.withLock {
        lateinit var form: Form
        form = Form(title, actions, dismiss, maxWidth, enabled) {
            body { index -> form.answer.complete(index) }
        }
        active = form
        try {
            form.answer.await()
        } finally {
            active = null
        }
    }

    suspend fun <T : Any> loading(title: String, cancel: String, work: suspend () -> T): T? = coroutineScope {
        val overlay = async {
            show(title, listOf(cancel)) {
                androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
        val task = async { work() }
        try {
            select<T?> {
                overlay.onAwait { null }
                task.onAwait { it }
            }
        } finally {
            overlay.cancel()
            task.cancel()
        }
    }

    @Composable
    fun Host() {
        val form = active
        if (form == null) {
            DesktopProgress.Host()
            return
        }
        key(form) {
            DisposableEffect(form) { onDispose { form.answer.complete(form.dismiss) } }
            KomiSheet(
                title = form.title,
                placement = KomiSheetPlacement.Center,
                maxWidth = form.maxWidth,
                onDismiss = { form.answer.complete(form.dismiss) },
                footer = {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 176.dp).verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
                    ) {
                        for (index in form.actions.indices.sortedBy { it == 1 }) {
                            val click: () -> Unit = { form.answer.complete(index) }
                            if (index == 1) {
                                Button(onClick = click, enabled = form.enabled(index)) { Text(form.actions[index]) }
                            } else {
                                TextButton(onClick = click, enabled = form.enabled(index)) { Text(form.actions[index]) }
                            }
                        }
                    }
                },
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    form.body(this)
                }
            }
        }
    }
}

@Composable
internal fun ToolList(
    maxHeight: Dp,
    gap: Dp,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val enabled = LocalScrollbarEnabled.current
    val interaction = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxWidth().heightIn(max = maxHeight).hoverable(interaction, enabled)) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(end = if (enabled) 12.dp else 0.dp),
            state = state,
            verticalArrangement = Arrangement.spacedBy(gap),
            content = content,
        )
        if (enabled) {
            val hovered by interaction.collectIsHoveredAsState()
            var visible by remember { mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(hovered, state.isScrollInProgress) {
                if (hovered || state.isScrollInProgress) visible = true else {
                    kotlinx.coroutines.delay(850)
                    visible = false
                }
            }
            val opacity = androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, label = "toolScroll")
            Box(Modifier.matchParentSize().graphicsLayer { alpha = opacity.value }) {
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(state),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    style = androidx.compose.foundation.LocalScrollbarStyle.current.copy(
                        thickness = 7.dp,
                        shape = RoundedCornerShape(32.dp),
                        unhoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                        hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    ),
                )
            }
        }
    }
}

@Composable
internal fun ToolResults(
    labels: List<String>,
    selected: Set<Int>,
    scroll: LazyListState = rememberLazyListState(),
    enabled: (Int) -> Boolean = { true },
    toggle: (Int) -> Unit,
) {
    ToolList(280.dp, 6.dp, scroll) {
        items(labels.size) { index ->
            val checked = index in selected
            val available = enabled(index)
            val colors = MaterialTheme.colorScheme
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (checked) colors.primaryContainer else colors.surfaceContainer.copy(alpha = LocalGlassMode.current.tabAlpha),
                contentColor = (if (checked) colors.onPrimaryContainer else colors.onSurface)
                    .copy(alpha = if (available) 1f else 0.38f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = labels[index],
                    modifier = Modifier.toggleable(
                        value = checked,
                        enabled = available,
                        role = androidx.compose.ui.semantics.Role.Checkbox,
                        onValueChange = { toggle(index) },
                    ).padding(14.dp),
                )
            }
        }
    }
}

@Composable
internal fun ToolPreview(value: String) {
    SelectionContainer { ToolNote(value) }
}

@Composable
internal fun ToolInput(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = change,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun ToolNote(value: String) {
    Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun ToolChoices(
    labels: List<String>,
    selected: (Int) -> Boolean,
    enabled: (Int) -> Boolean = { true },
    choose: (Int) -> Unit,
) {
    if (labels.size > 10) {
        key(labels) {
            ToolResults(labels, labels.indices.filter(selected).toSet(), enabled = enabled, toggle = choose)
        }
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = selected(index),
                enabled = enabled(index),
                onClick = { choose(index) },
                label = { Text(label) },
                shape = RoundedCornerShape(14.dp),
            )
        }
    }
}
