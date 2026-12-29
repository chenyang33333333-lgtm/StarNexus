package zed.rainxch.tweaks.presentation.components.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import zed.rainxch.githubstore.core.presentation.res.sn_find_tool
import zed.rainxch.githubstore.core.presentation.res.sn_no_tool
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import zed.rainxch.core.presentation.components.buttons.KomiIconButton
import zed.rainxch.core.presentation.components.text.KomiText
import zed.rainxch.core.presentation.components.text.KomiTextRole
import zed.rainxch.core.presentation.locals.LocalPersonality
import zed.rainxch.core.presentation.personality.MangaPersonality
import zed.rainxch.core.domain.model.appearance.AccentId
import zed.rainxch.core.presentation.personality.manga.decoration.gridPaper
import zed.rainxch.core.presentation.personality.manga.decoration.hardShadow
import zed.rainxch.githubstore.core.presentation.res.Res
import zed.rainxch.githubstore.core.presentation.res.section_look_and_feel
import zed.rainxch.githubstore.core.presentation.res.tweaks_title
import zed.rainxch.githubstore.core.presentation.res.star_system
import zed.rainxch.githubstore.core.presentation.res.zentra_setup_list
import zed.rainxch.githubstore.core.presentation.res.zentra_search_title
import zed.rainxch.githubstore.core.presentation.res.hotkey_title
import zed.rainxch.githubstore.core.presentation.res.zentra_alt_title
import zed.rainxch.githubstore.core.presentation.res.pc_review
import zed.rainxch.githubstore.core.presentation.res.pc_sync_title
import zed.rainxch.githubstore.core.presentation.res.zentra_collection_title
import zed.rainxch.githubstore.core.presentation.res.zentra_zip_title
import zed.rainxch.githubstore.core.presentation.res.zentra_portable_title
import zed.rainxch.githubstore.core.presentation.res.zentra_updates_title
import zed.rainxch.githubstore.core.presentation.res.sn_self_update
import zed.rainxch.githubstore.core.presentation.res.zentra_backup_title
import zed.rainxch.githubstore.core.presentation.res.zentra_queue_title
import zed.rainxch.githubstore.core.presentation.res.win_lookup
import zed.rainxch.githubstore.core.presentation.res.source_build_title
import zed.rainxch.githubstore.core.presentation.res.sandbox_title
import zed.rainxch.githubstore.core.presentation.res.win_inventory
import zed.rainxch.githubstore.core.presentation.res.zentra_runtime_title
import zed.rainxch.githubstore.core.presentation.res.zentra_publishers_title
import zed.rainxch.core.presentation.components.surfaces.LocalDesktopCommands
import zed.rainxch.githubstore.core.presentation.res.navigate_back
import zed.rainxch.tweaks.presentation.TweaksAction
import zed.rainxch.tweaks.presentation.TweaksState
import zed.rainxch.core.domain.model.appearance.AppPersonality
import zed.rainxch.githubstore.core.presentation.res.*
import zed.rainxch.tweaks.presentation.components.shell.SettingsSectionHead
import zed.rainxch.tweaks.presentation.components.sections.languageRow
import zed.rainxch.tweaks.presentation.components.sections.downloadSettings
import zed.rainxch.tweaks.presentation.components.sections.translationSectionContent
import zed.rainxch.tweaks.presentation.components.sections.connectionSectionContent
import zed.rainxch.tweaks.presentation.components.sections.SourcesSectionContent
import zed.rainxch.tweaks.presentation.components.shell.TweaksDecorSlot
import zed.rainxch.tweaks.presentation.components.shell.tweaksKicker
import zed.rainxch.tweaks.presentation.components.sections.lookAndFeelSection
import zed.rainxch.tweaks.presentation.components.sections.privacySection

enum class DesktopSection(val slot: TweaksDecorSlot) {
    LOOK(TweaksDecorSlot.LookAndFeel),
    LANGUAGE(TweaksDecorSlot.LookAndFeel),
    DOWNLOADS(TweaksDecorSlot.InstallsUpdates),
    CONNECTIVITY(TweaksDecorSlot.Connectivity),
    PRIVACY(TweaksDecorSlot.PrivacyData),

}

@Composable
private fun DesktopSection.label(): String =
    when (this) {
        DesktopSection.LOOK -> stringResource(Res.string.section_look_and_feel)
        DesktopSection.CONNECTIVITY -> stringResource(Res.string.nav_network)
        DesktopSection.PRIVACY -> stringResource(Res.string.nav_privacy)
        DesktopSection.LANGUAGE -> stringResource(Res.string.nav_language)
        DesktopSection.DOWNLOADS -> stringResource(Res.string.sn_folder)
    }

@Composable
fun TweaksDesktopContent(
    state: TweaksState,
    onAction: (TweaksAction) -> Unit,
    personality: AppPersonality,
    accent: AccentId,
    onPersonalitySelected: (AppPersonality) -> Unit,
    onAccentSelected: (AccentId) -> Unit,
    currentLanguageLabel: String,
    onOpenLanguage: () -> Unit,
    onOpenFeedback: () -> Unit,
    onNavigateToMirrorPicker: () -> Unit,
    onNavigateToAiSettings: () -> Unit,
    onNavigateToHiddenRepositories: () -> Unit,
    onNavigateToHostTokens: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPersonality.current.colors
    val isManga = LocalPersonality.current is MangaPersonality

    Row(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .width(254.dp)
                    .fillMaxHeight()
                    .background(colors.surface)
                    .drawBehind {
                        val stroke = (if (isManga) 3.dp else 1.dp).toPx()
                        drawLine(
                            color = if (isManga) colors.outline else colors.outlineVariant,
                            start = Offset(size.width - stroke / 2f, 0f),
                            end = Offset(size.width - stroke / 2f, size.height),
                            strokeWidth = stroke,
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                KomiIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(Res.string.navigate_back),
                    onClick = onNavigateBack,
                )
                KomiText(
                    text = stringResource(Res.string.tweaks_title),
                    role = KomiTextRole.ScreenTitle,
                    color = colors.onSurface,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            tweaksKicker(TweaksDecorSlot.SettingsNavTitle)?.let { navKicker ->
                KomiText(
                    text = navKicker,
                    role = KomiTextRole.Caption,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, bottom = 14.dp),
                )
            }
            val commands = LocalDesktopCommands.current
            var search by rememberSaveable { mutableStateOf("") }
            val query = search.trim()
            val scroll = rememberScrollState()
            if (commands != null) {
                androidx.compose.material3.OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { androidx.compose.material3.Text(stringResource(Res.string.sn_find_tool)) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    trailingIcon = if (search.isEmpty()) null else {
                        { androidx.compose.material3.TextButton(onClick = { search = "" }) { androidx.compose.material3.Text("×") } }
                    },
                )
            }
            androidx.compose.runtime.LaunchedEffect(query) { scroll.scrollTo(0) }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)) {
                var found = false
                KomiText(
                    text = stringResource(Res.string.nav_settings), role = KomiTextRole.Caption,
                    color = colors.onSurfaceVariant, modifier = Modifier.padding(10.dp),
                )
                DesktopSection.entries.forEach { entry ->
                    if (entry == DesktopSection.DOWNLOADS && commands?.downloads == null) return@forEach
                    val section = entry.label()
                    val keywords = when (entry) {
                        DesktopSection.LOOK -> Res.string.nav_look_keys
                        DesktopSection.LANGUAGE -> Res.string.nav_lang_keys
                        DesktopSection.DOWNLOADS -> Res.string.nav_download_keys
                        DesktopSection.CONNECTIVITY -> Res.string.nav_net_keys
                        DesktopSection.PRIVACY -> Res.string.nav_privacy_keys
                    }
                    if (!section.contains(query, true) && !stringResource(keywords).contains(query, true)) return@forEach
                    found = true
                    NavRow(
                        label = section,
                        kicker = null,
                        active = state.desktopSection == entry,
                        onClick = { onAction(TweaksAction.OnDesktopSectionSelected(entry)) },
                    )
                }
                for ((id, click) in listOf(Res.string.sn_ai_title to onNavigateToAiSettings, Res.string.tweaks_entry_feedback to onOpenFeedback)) {
                    val title = stringResource(id)
                    val aliases = stringResource(if (id == Res.string.sn_ai_title) Res.string.nav_ai_keys else Res.string.feedback_hub_subtitle)
                    if (title.contains(query, true) || aliases.contains(query, true)) {
                        found = true
                        NavRow(title, "›", false, click)
                    }
                }
                if (commands != null) {
                    val groups = listOf(
                        Res.string.nav_search to listOf(
                            Res.string.zentra_search_title,
                            Res.string.zentra_alt_title,
                            Res.string.win_lookup,
                            Res.string.hotkey_title,
                        ),
                        Res.string.nav_collections to listOf(
                            Res.string.zentra_collection_title,
                            Res.string.pc_sync_title,
                        ),
                        Res.string.nav_install to listOf(
                            Res.string.zentra_setup_list,
                            Res.string.zentra_queue_title,
                            Res.string.win_inventory,
                            Res.string.pc_review,
                        ),
                        Res.string.nav_update to listOf(
                            Res.string.sn_self_update,
                            Res.string.zentra_updates_title,
                            Res.string.zentra_backup_title,
                        ),
                        Res.string.nav_portable to listOf(
                            Res.string.zentra_portable_title,
                            Res.string.zentra_zip_title,
                        ),
                        Res.string.star_system to listOf(
                            Res.string.zentra_runtime_title,
                            Res.string.source_build_title,
                            Res.string.sandbox_title,
                            Res.string.zentra_publishers_title,
                        ),
                    )
                    for ((heading, entries) in groups) {
                        val name = stringResource(heading)
                        val matches = entries.mapNotNull { id ->
                            val title = stringResource(when (id) {
                                Res.string.win_inventory -> Res.string.nav_inventory
                                Res.string.zentra_updates_title -> Res.string.nav_updates
                                Res.string.zentra_setup_list -> Res.string.nav_setup
                                Res.string.zentra_queue_title -> Res.string.nav_queue
                                else -> id
                            }).trimEnd('…')
                            val original = stringResource(id)
                            if (name.contains(query, true) || title.contains(query, true) || original.contains(query, true)) id to title else null
                        }
                        var collapsed by rememberSaveable { mutableStateOf(false) }
                        if (matches.isEmpty()) continue
                        found = true
                        val hidden = query.isEmpty() && collapsed
                        KomiText(
                            text = name + if (query.isNotEmpty()) "" else if (hidden) "  ›" else "  ⌄",
                            role = KomiTextRole.Caption,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().clickable(enabled = query.isEmpty()) { collapsed = !collapsed }
                                .padding(start = 11.dp, top = 16.dp, bottom = 8.dp),
                        )
                        if (hidden) continue
                        for ((key, label) in matches) {
                            NavRow(
                                label = label,
                                kicker = null,
                                active = false,
                                onClick = commands.tools.getValue(key),
                            )
                        }
                    }
                    if (!found) KomiText(text = stringResource(Res.string.sn_no_tool), role = KomiTextRole.Caption)
                }
            }
        }

        val pageScroll = rememberScrollState()
        androidx.compose.runtime.LaunchedEffect(state.desktopSection) { pageScroll.scrollTo(0) }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .gridPaper(colors.onSurface, colors.gridOpacity)
                    .verticalScroll(pageScroll),
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (state.desktopSection) {
                    DesktopSection.LOOK ->
                        lookAndFeelSection(
                            state = state,
                            onAction = onAction,
                            personality = personality,
                            accent = accent,
                            onPersonalitySelected = onPersonalitySelected,
                            onAccentSelected = onAccentSelected,
                            currentLanguageLabel = currentLanguageLabel,
                            onOpenLanguage = onOpenLanguage,
                            includeLanguage = false,
                        )

                    DesktopSection.LANGUAGE -> {
                        SettingsSectionHead(state.desktopSection.label(), state.desktopSection.slot)
                        languageRow(currentLanguageLabel, onOpenLanguage)
                        translationSectionContent(state, onAction)
                    }
                    DesktopSection.DOWNLOADS -> {
                        SettingsSectionHead(state.desktopSection.label(), state.desktopSection.slot)
                        downloadSettings()
                    }
                    DesktopSection.CONNECTIVITY -> {
                        SettingsSectionHead(state.desktopSection.label(), state.desktopSection.slot)
                        SourcesSectionContent(state, onAction, onNavigateToMirrorPicker = onNavigateToMirrorPicker)
                        connectionSectionContent(state, onAction)
                    }
                    DesktopSection.PRIVACY -> {
                        SettingsSectionHead(state.desktopSection.label(), state.desktopSection.slot)
                        privacySection(
                            showHead = false,
                            state = state,
                            onAction = onAction,
                            onNavigateToHiddenRepositories = onNavigateToHiddenRepositories,
                            onNavigateToHostTokens = onNavigateToHostTokens,
                        )
                    }


                }
            }
        }
    }
}

@Composable
private fun NavRow(
    label: String,
    kicker: String?,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPersonality.current.colors
    val isManga = LocalPersonality.current is MangaPersonality
    val hover = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val shape = RoundedCornerShape(LocalPersonality.current.shape.cornerSmall)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = 3.dp)
                .clip(shape)
                .then(
                    if (active) {
                        if (isManga) {
                            Modifier
                                .hardShadow(DpOffset(3.dp, 3.dp), colors.shadow, shape)
                                .background(colors.primary, shape)
                                .border(2.5.dp, colors.outline, shape)
                        } else {
                            Modifier.background(if (colors.isDark) colors.primary.copy(alpha = 0.18f) else colors.primary, shape)
                        }
                    } else {
                        Modifier
                    },
                )
                .heightIn(min = 37.dp)
                .then(if (hovered && !active) Modifier.background(colors.onSurface.copy(alpha = 0.08f)) else Modifier)
                .clickable(interactionSource = hover, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
                .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        KomiText(
            text = label,
            role = KomiTextRole.Label,
            color = if (active && !isManga && colors.isDark) colors.primary else if (active) colors.onPrimary else colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (kicker != null) {
            KomiText(
                text = kicker,
                role = KomiTextRole.Caption,
                color = if (active) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}
