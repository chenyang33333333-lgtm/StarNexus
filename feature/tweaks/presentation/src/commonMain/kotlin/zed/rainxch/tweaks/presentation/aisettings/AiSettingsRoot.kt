package zed.rainxch.tweaks.presentation.aisettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import zed.rainxch.core.presentation.components.surfaces.LocalDesktopCommands
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import zed.rainxch.githubstore.core.presentation.res.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import zed.rainxch.core.presentation.components.bars.KomiTopBar
import zed.rainxch.core.presentation.components.buttons.KomiButton
import zed.rainxch.core.presentation.components.buttons.KomiButtonSize
import zed.rainxch.core.presentation.components.buttons.KomiButtonVariant
import zed.rainxch.core.presentation.components.inputs.KomiTextField
import zed.rainxch.core.presentation.components.overlays.rememberKomiToastState
import zed.rainxch.core.presentation.components.scaffold.KomiScaffold
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.core.presentation.utils.ObserveAsEvents
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_clear_key
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_config_error_endpoint
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_config_intro
import zed.rainxch.githubstore.core.presentation.res.sn_ai_title
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_endpoint_label
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_model
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_error_storage
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_key_helper
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_key_label
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_model_label
import zed.rainxch.githubstore.core.presentation.res.ai_settings_key_cleared
import zed.rainxch.githubstore.core.presentation.res.ai_settings_save
import zed.rainxch.githubstore.core.presentation.res.ai_settings_saved
import zed.rainxch.tweaks.presentation.components.shell.SettingsGroup
import zed.rainxch.tweaks.presentation.components.shell.TweaksDecorSlot
import zed.rainxch.tweaks.presentation.components.shell.tweaksKicker

@Composable
fun AiSettingsRoot(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toastState = rememberKomiToastState()
    val coroutineScope = rememberCoroutineScope()

    ObserveAsEvents(viewModel.events) { event ->
        val message =
            when (event) {
                AiSettingsEvent.Saved -> Res.string.ai_settings_saved
                AiSettingsEvent.KeyCleared -> Res.string.ai_settings_key_cleared
            }
        coroutineScope.launch { toastState.success(getString(message)) }
    }

    KomiScaffold(
        grid = true,
        screentone = true,
        topBar = {
            KomiTopBar(
                title = stringResource(Res.string.sn_ai_title),
                titleAccent = tweaksKicker(TweaksDecorSlot.Connectivity),
                onBack = onNavigateBack,
            )
        },
        toastState = toastState,
    ) { padding ->
        AiSettingsScreen(
            state = state,
            onAction = viewModel::onAction,
            modifier = modifier.fillMaxSize().padding(padding),
        )
    }
}

@Composable
private fun AiSettingsScreen(
    state: AiSettingsState,
    onAction: (AiSettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val desktop = LocalDesktopCommands.current
    val tools = desktop?.agents
    val scope = rememberCoroutineScope()
    val idle = !state.isLoading && !state.isSaving && state.inference != 1
    var confirm by remember(state.baseUrl, state.model, state.apiKey) { mutableStateOf(false) }
    var manual by remember(state.baseUrl) { mutableStateOf(false) }
    Column(
        modifier = modifier.wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KomiText(
            text = stringResource(Res.string.ai_analysis_config_intro),
            role = KomiTextRole.Body,
            color = LocalPersonality.current.colors.onSurfaceVariant,
        )
        if (tools != null) {
            var expanded by remember { mutableStateOf(false) }
            KomiButton(
                label = stringResource(Res.string.sn_ai_agents) + " · " + tools.size + if (expanded) " ▴" else " ▾",
                onClick = { expanded = !expanded },
                variant = KomiButtonVariant.Tonal,
            )
            if (expanded) {
                KomiText(text = stringResource(Res.string.sn_ai_probe), role = KomiTextRole.Body)
                desktop.toggleBridge?.let { toggle ->
                    var details by remember(desktop.bridgeEnabled) { mutableStateOf("") }
                    var configOpen by remember { mutableStateOf(false) }
                    var probe by remember(desktop.bridgeEnabled) {
                        mutableStateOf(if (desktop.bridgeEnabled) Res.string.sn_link_status else Res.string.sn_link_closed)
                    }
                    KomiText(text = stringResource(probe), role = KomiTextRole.Label)
                    KomiText(text = stringResource(Res.string.sn_bridge_note), role = KomiTextRole.Body)
                    KomiButton(
                        label = stringResource(if (desktop.bridgeEnabled) Res.string.sn_bridge_off else Res.string.sn_bridge_on),
                        onClick = toggle,
                        variant = KomiButtonVariant.Tonal,
                    )
                    if (desktop.bridgeEnabled) {
                        KomiButton(
                            label = stringResource(Res.string.sn_link_check),
                            enabled = probe != Res.string.sn_link_busy,
                            onClick = {
                                probe = Res.string.sn_link_busy
                                scope.launch {
                                    probe = if (desktop.probeBridge()) Res.string.sn_link_ok else Res.string.sn_link_fail
                                }
                            },
                        )
                    }
                    KomiButton(label = stringResource(Res.string.sn_bridge_config), onClick = { configOpen = !configOpen })
                    if (configOpen) {
                        val config = remember { desktop.bridgeConfig() }
                        if (config == null) {
                            KomiText(text = stringResource(Res.string.sn_link_missing), role = KomiTextRole.Body)
                        } else {
                            var feedback by remember { mutableStateOf("") }
                            val copied = stringResource(Res.string.sn_link_copied)
                            val failed = stringResource(Res.string.sn_link_error)
                            val copy = stringResource(Res.string.sn_link_copy)
                            for ((format, snippet) in listOf("Codex · TOML" to config.toml, "MCP · JSON" to config.json)) {
                                KomiButton(
                                    label = "$copy $format",
                                    variant = KomiButtonVariant.Tonal,
                                    onClick = { feedback = if (desktop.copyConfig(snippet)) "$format · $copied" else failed },
                                )
                                androidx.compose.foundation.text.selection.SelectionContainer {
                                    KomiText(text = snippet, role = KomiTextRole.Caption)
                                }
                            }
                            if (feedback.isNotEmpty()) KomiText(text = feedback, role = KomiTextRole.Label)
                        }
                    }
                    KomiButton(label = stringResource(Res.string.sn_bridge_history), onClick = { details = desktop.bridgeHistory() })
                    if (details.isNotEmpty()) androidx.compose.foundation.text.selection.SelectionContainer {
                        KomiText(text = details, role = KomiTextRole.Caption)
                    }
                }
                tools.forEach { tool ->
                    var result by remember(tool.path) { mutableStateOf("") }
                    KomiText(text = tool.path, role = KomiTextRole.Caption)
                    KomiButton(
                        label = tool.name + " --version  " + result,
                        enabled = result != "…",
                        onClick = {
                            result = "…"
                            scope.launch { result = if (tool.check()) "✓" else "✗" }
                        },
                    )
                }
            }
        }
        SettingsGroup {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val custom = stringResource(Res.string.sn_ai_custom)
                AiPicker(stringResource(Res.string.sn_ai_provider), state.provider.ifBlank { custom }, presets.keys.toList() + custom, idle) {
                    onAction(AiSettingsAction.Select(if (it == custom) "" else it, presets[it]?.first().orEmpty()))
                }
                if (state.provider.isNotEmpty()) {
                    AiPicker(stringResource(Res.string.ai_analysis_endpoint_label), state.baseUrl, presets.getValue(state.provider), idle) {
                        onAction(AiSettingsAction.Select(state.provider, it))
                    }
                } else KomiTextField(
                    value = state.baseUrl,
                    onValueChange = { onAction(AiSettingsAction.OnBaseUrlChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_endpoint_label),
                    placeholder = "https://api.example.com/v1",
                    keyboardType = KeyboardType.Uri,
                    enabled = idle,
                    error = state.error.text(AiSettingsField.BASE_URL, Res.string.ai_analysis_config_error_endpoint),
                    modifier = Modifier.fillMaxWidth(),
                )
                KomiTextField(
                    value = state.apiKey,
                    onValueChange = { onAction(AiSettingsAction.OnApiKeyChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_key_label),
                    helper = stringResource(Res.string.ai_analysis_key_helper),
                    password = true,
                    keyboardType = KeyboardType.Password,
                    enabled = idle,
                    error = state.error.text(AiSettingsField.API_KEY, Res.string.ai_analysis_error_storage),
                    modifier = Modifier.fillMaxWidth(),
                )
                KomiButton(
                    onClick = { onAction(AiSettingsAction.Refresh) },
                    label = stringResource(Res.string.sn_ai_refresh),
                    enabled = idle && state.status != 1,
                    size = KomiButtonSize.Sm,
                )
                val hint = when (state.status) {
                    0 -> null
                    1 -> stringResource(Res.string.sn_ai_loading)
                    -1 -> stringResource(Res.string.ai_analysis_config_error_endpoint)
                    401, 403 -> stringResource(Res.string.ai_analysis_error_unauthorized)
                    429 -> stringResource(Res.string.ai_analysis_error_rate_limited)
                    -2 -> stringResource(Res.string.sn_ai_bad_list)
                    -3 -> stringResource(Res.string.sn_ai_timeout)
                    -6 -> stringResource(Res.string.ai_analysis_error_unreachable)
                    404, 405, 501 -> stringResource(Res.string.sn_ai_no_list)
                    200 -> if (state.models.isEmpty()) stringResource(Res.string.sn_ai_manual)
                        else stringResource(Res.string.sn_ai_found) + " · ${state.models.size} · ${state.elapsed} ms"
                    else -> stringResource(Res.string.sn_ai_manual) + if (state.status > 0) " (HTTP ${state.status})" else ""
                }
                if (hint != null) KomiText(
                    text = hint + if (state.status != 1 && (state.status != 200 || state.models.isEmpty())) " · ${state.elapsed} ms" else "",
                    role = KomiTextRole.Body,
                )
                if (state.error == AiSettingsField.MODEL && state.models.isNotEmpty()) {
                    KomiText(text = stringResource(Res.string.ai_analysis_error_model), role = KomiTextRole.Body)
                }
                if (state.models.isNotEmpty()) {
                    AiPicker(stringResource(Res.string.ai_analysis_model_label), state.model, state.models, idle) {
                        onAction(AiSettingsAction.OnModelChanged(it))
                    }
                }
                if (state.models.isNotEmpty()) KomiButton(
                    label = stringResource(Res.string.sn_ai_manual_model) + if (manual) " −" else " +",
                    onClick = { manual = !manual },
                    enabled = idle,
                    variant = KomiButtonVariant.Text,
                    size = KomiButtonSize.Sm,
                )
                if (manual || state.models.isEmpty() || (state.model.isNotBlank() && state.model !in state.models)) KomiTextField(
                    value = state.model,
                    onValueChange = { onAction(AiSettingsAction.OnModelChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_model_label),
                    enabled = idle,
                    error = state.error.text(AiSettingsField.MODEL, Res.string.ai_analysis_error_model),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.inference == 1) {
                    KomiButton(label = stringResource(Res.string.cancel), onClick = { onAction(AiSettingsAction.CancelTest) })
                } else if (confirm) {
                    KomiText(text = stringResource(Res.string.sn_ai_consent), role = KomiTextRole.Body)
                    KomiText(text = "${state.baseUrl}\n${state.model}\nReply with OK.", role = KomiTextRole.Body)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KomiButton(label = stringResource(Res.string.cancel), onClick = { confirm = false }, variant = KomiButtonVariant.Text)
                        KomiButton(label = stringResource(Res.string.sn_ai_send), enabled = idle && state.status != 1, onClick = {
                            confirm = false
                            onAction(AiSettingsAction.TestInference)
                        })
                    }
                } else {
                    KomiButton(
                        label = stringResource(Res.string.sn_ai_verify),
                        enabled = idle && state.model.isNotBlank() && state.status != 1,
                        onClick = { confirm = true },
                        variant = KomiButtonVariant.Tonal,
                    )
                }
                if (state.inference != 0) {
                    val outcome = when (state.inference) {
                        1 -> stringResource(Res.string.sn_ai_testing)
                        200 -> stringResource(Res.string.sn_ai_verified)
                        401, 403 -> stringResource(Res.string.ai_analysis_error_unauthorized)
                        429 -> stringResource(Res.string.ai_analysis_error_rate_limited)
                        -1 -> stringResource(Res.string.ai_analysis_config_error_endpoint)
                        -2 -> stringResource(Res.string.ai_analysis_error_unreachable)
                        -3 -> stringResource(Res.string.sn_ai_timeout)
                        -4 -> stringResource(Res.string.ai_analysis_error_model)
                        else -> stringResource(Res.string.sn_ai_failed_test) + if (state.inference > 0) " (HTTP ${state.inference})" else ""
                    }
                    KomiText(text = outcome + if (state.inference == 1) "" else " · ${state.testMillis} ms", role = KomiTextRole.Body)
                }
                if (state.hasStoredKey) {
                    KomiButton(
                        onClick = { onAction(AiSettingsAction.OnClearApiKey) },
                        label = stringResource(Res.string.ai_analysis_clear_key),
                        variant = KomiButtonVariant.Text,
                        size = KomiButtonSize.Sm,
                        enabled = idle,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
                KomiButton(
                    onClick = { onAction(AiSettingsAction.OnSave) },
                    label = stringResource(Res.string.ai_settings_save),
                    variant = KomiButtonVariant.Tonal,
                    size = KomiButtonSize.Sm,
                    enabled = idle && state.status != 1 && state.model.isNotBlank() &&
                        (state.status !in listOf(401, 403) || state.inference == 200),
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

@Composable
private fun AiSettingsField?.text(
    shownFor: AiSettingsField,
    resource: StringResource,
): String? = if (this == shownFor) stringResource(resource) else null

@Composable
fun AiPicker(label: String, value: String, options: List<String>, enabled: Boolean, select: (String) -> Unit) {
    var open by remember(options) { mutableStateOf(false) }
    var query by remember(open) { mutableStateOf("") }
    val colors = LocalPersonality.current.colors
    val density = LocalDensity.current
    var width by remember { mutableStateOf(0.dp) }
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.fillMaxWidth().onSizeChanged { width = with(density) { it.width.toDp() } }) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(shape).background(colors.primary.copy(alpha = if (open) 0.15f else 0.07f))
                .clickable(enabled = enabled) { open = !open }.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KomiText(text = label, color = colors.onSurfaceVariant, role = KomiTextRole.Caption)
            KomiText(text = value.ifBlank { "—" }, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            KomiText(text = if (open) "▴" else "▾", color = colors.primary)
        }
        if (open && width > 0.dp) {
            val matches = remember(options, query, value) {
                options.filter { it.contains(query.trim(), ignoreCase = true) }.sortedByDescending { it == value }
            }
            DropdownMenu(
                expanded = true,
                onDismissRequest = { open = false },
                modifier = Modifier.width(width),
                shape = shape,
                containerColor = colors.surface,
            ) {
                if (options.size > 6) {
                    KomiTextField(
                        value = query, onValueChange = { query = it },
                        label = stringResource(Res.string.sn_ai_search),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (matches.isEmpty()) KomiText(text = stringResource(Res.string.sn_ai_none), modifier = Modifier.padding(16.dp))
                androidx.compose.runtime.key(query) {
                    LazyColumn(Modifier.width(width).height((matches.size.coerceAtMost(6) * 44).dp).padding(horizontal = 6.dp)) {
                        items(matches) { option ->
                            val selected = value == option
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(colors.primary.copy(alpha = if (selected) 0.14f else 0f))
                                    .clickable { open = false; select(option) }
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                KomiText(text = option, modifier = Modifier.weight(1f), color = if (selected) colors.primary else colors.onSurface)
                                if (selected) KomiText(text = "✓", color = colors.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
