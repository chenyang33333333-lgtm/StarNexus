package zed.rainxch.tweaks.presentation.aisettings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import zed.rainxch.githubstore.core.presentation.res.ai_analysis_dialog_title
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
                title = stringResource(Res.string.ai_analysis_dialog_title),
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
    val idle = !state.isLoading && !state.isSaving
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KomiText(
            text = stringResource(Res.string.ai_analysis_config_intro),
            role = KomiTextRole.Body,
            color = LocalPersonality.current.colors.onSurfaceVariant,
        )
        SettingsGroup {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KomiTextField(
                    value = state.baseUrl,
                    onValueChange = { onAction(AiSettingsAction.OnBaseUrlChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_endpoint_label),
                    placeholder = "https://api.example.com/v1",
                    keyboardType = KeyboardType.Uri,
                    enabled = !state.isLoading,
                    error = state.error.text(AiSettingsField.BASE_URL, Res.string.ai_analysis_config_error_endpoint),
                    modifier = Modifier.fillMaxWidth(),
                )
                KomiTextField(
                    value = state.model,
                    onValueChange = { onAction(AiSettingsAction.OnModelChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_model_label),
                    enabled = !state.isLoading,
                    error = state.error.text(AiSettingsField.MODEL, Res.string.ai_analysis_error_model),
                    modifier = Modifier.fillMaxWidth(),
                )
                KomiTextField(
                    value = state.apiKey,
                    onValueChange = { onAction(AiSettingsAction.OnApiKeyChanged(it)) },
                    label = stringResource(Res.string.ai_analysis_key_label),
                    helper = stringResource(Res.string.ai_analysis_key_helper),
                    password = true,
                    keyboardType = KeyboardType.Password,
                    enabled = !state.isLoading,
                    error = state.error.text(AiSettingsField.API_KEY, Res.string.ai_analysis_error_storage),
                    modifier = Modifier.fillMaxWidth(),
                )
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
                    enabled = idle,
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
