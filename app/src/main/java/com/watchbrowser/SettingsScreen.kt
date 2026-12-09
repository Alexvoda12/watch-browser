package com.watchbrowser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class SettingsDialog { HOME, STARTUP, SCALE, COOKIES, THEME, LANGUAGE }

@Composable
fun SettingsScreen(
    settings: SettingsData,
    isPrivate: Boolean,
    onBack: () -> Unit,
    onUpdateSettings: ((SettingsData) -> SettingsData) -> Unit,
    onPickEngine: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPasswords: () -> Unit,
    onOpenClearData: () -> Unit,
    onOpenAbout: () -> Unit,
    onEditHomePage: (String) -> Unit,
    onExitPrivate: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var exitConfirm by remember { mutableStateOf(false) }

    ScreenScaffold(
        title = strings.settings,
        onBack = onBack,
    ) {
        if (isPrivate) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.privateColor.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WatchIcon(Icons.Filled.VisibilityOff, null, tint = palette.privateColor, size = 15.dp)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Column(Modifier.weight(1f)) {
                    WatchText(
                        strings.privateSession,
                        size = 10.5.sp,
                        color = palette.privateColor,
                        weight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    WatchText(
                        strings.privateModeSubtitle,
                        size = 8.5.sp,
                        color = palette.secondary,
                        maxLines = 2,
                    )
                }
            }
        }

        SectionLabel(strings.general)
        SettingsRow(
            title = strings.settingsSearchEngine,
            value = settings.searchEngine.label,
            leading = Icons.Filled.Search,
            onClick = onPickEngine,
        )
        SettingsRow(
            title = strings.settingsHomePage,
            value = settings.homePage?.let { hostOf(it).ifBlank { strings.customUrl } }
                ?: strings.startScreen,
            leading = Icons.Filled.Home,
            onClick = { dialog = SettingsDialog.HOME },
        )
        SettingsRow(
            title = strings.startup,
            value = if (settings.startupMode == StartupMode.LAST_PAGE) strings.startupLast else strings.startupStart,
            leading = Icons.Filled.PlayArrow,
            onClick = { dialog = SettingsDialog.STARTUP },
        )
        SettingsRow(
            title = strings.pageScale,
            value = if (settings.pageScale == 0) strings.fitToWidth else "${settings.pageScale}%",
            leading = Icons.Filled.ZoomIn,
            onClick = { dialog = SettingsDialog.SCALE },
        )

        SectionLabel(strings.browser)
        SettingsSwitchRow(
            title = strings.desktopMode,
            checked = settings.desktopMode,
            onToggle = { onUpdateSettings { it.copy(desktopMode = !it.desktopMode) } },
            leading = Icons.Filled.DesktopWindows,
        )
        SettingsSwitchRow(
            title = strings.adblock,
            checked = settings.adblock,
            onToggle = { onUpdateSettings { it.copy(adblock = !it.adblock) } },
            leading = Icons.Filled.Block,
        )
        SettingsSwitchRow(
            title = strings.javaScript,
            checked = settings.javaScript,
            onToggle = { onUpdateSettings { it.copy(javaScript = !it.javaScript) } },
            leading = Icons.Filled.Code,
        )
        SettingsSwitchRow(
            title = strings.blockPopups,
            checked = settings.blockPopups,
            onToggle = { onUpdateSettings { it.copy(blockPopups = !it.blockPopups) } },
            leading = Icons.Filled.Tab,
        )
        SettingsSwitchRow(
            title = strings.powerSaving,
            subtitle = strings.powerSavingHint,
            checked = settings.powerSaving,
            onToggle = { onUpdateSettings { it.copy(powerSaving = !it.powerSaving) } },
            leading = Icons.Filled.BatterySaver,
        )
        SettingsRow(
            title = strings.cookies,
            value = when (settings.cookiePolicy) {
                CookiePolicy.ALL -> strings.cookiesAll
                CookiePolicy.THIRD_PARTY -> strings.cookiesThirdParty
                CookiePolicy.BLOCK_ALL -> strings.cookiesBlockAll
            },
            leading = Icons.Filled.Settings,
            onClick = { dialog = SettingsDialog.COOKIES },
        )

        SectionLabel(strings.appearance)
        SettingsRow(
            title = strings.theme,
            value = if (settings.theme == ThemeId.ONE_UI) strings.themeOneUi else strings.themeBlackBlue,
            leading = Icons.Filled.Palette,
            onClick = { dialog = SettingsDialog.THEME },
        )
        SettingsRow(
            title = strings.language,
            value = when (settings.language) {
                Language.SYSTEM -> strings.systemLanguage
                Language.RU -> strings.russian
                Language.EN -> strings.english
            },
            leading = Icons.Filled.Language,
            onClick = { dialog = SettingsDialog.LANGUAGE },
        )

        SectionLabel(strings.data)
        SettingsRow(
            title = strings.bookmarks,
            leading = Icons.Filled.Bookmark,
            onClick = onOpenBookmarks,
        )
        SettingsRow(
            title = strings.history,
            leading = Icons.Filled.History,
            onClick = onOpenHistory,
        )
        SettingsRow(
            title = strings.downloads,
            leading = Icons.Filled.Download,
            onClick = onOpenDownloads,
        )
        if (!isPrivate) {
            SettingsRow(
                title = strings.passwords,
                subtitle = strings.passwordsHint,
                leading = Icons.Filled.Lock,
                onClick = onOpenPasswords,
            )
        }
        SettingsRow(
            title = strings.clearData,
            leading = Icons.Filled.Delete,
            accent = palette.error,
            onClick = onOpenClearData,
        )
        SettingsRow(
            title = strings.about,
            leading = Icons.Filled.Info,
            onClick = onOpenAbout,
        )

        if (isPrivate) {
            SectionLabel(strings.privateMode)
            SettingsRow(
                title = strings.exitPrivate,
                subtitle = strings.privateModeSubtitle,
                leading = Icons.Filled.VisibilityOff,
                accent = palette.error,
                onClick = { exitConfirm = true },
            )
        }
        Spacer(Modifier.height(14.dp))
    }

    when (dialog) {
        SettingsDialog.HOME -> ModalMenu(
            title = strings.settingsHomePage,
            onDismiss = { dialog = null },
            items = buildList {
                add(MenuItem(
                    label = strings.startScreen,
                    icon = if (settings.homePage == null) Icons.Filled.Check else null,
                    onClick = { onUpdateSettings { it.copy(homePage = null) } },
                ))
                add(MenuItem(
                    label = strings.customUrl,
                    icon = if (settings.homePage != null) Icons.Filled.Check else null,
                    onClick = { onEditHomePage(settings.homePage ?: "") },
                ))
            },
        )

        SettingsDialog.STARTUP -> ModalMenu(
            title = strings.startup,
            onDismiss = { dialog = null },
            items = listOf(
                MenuItem(
                    label = strings.startupStart,
                    icon = if (settings.startupMode == StartupMode.START_PAGE) Icons.Filled.Check else null,
                    onClick = { onUpdateSettings { it.copy(startupMode = StartupMode.START_PAGE) } },
                ),
                MenuItem(
                    label = strings.startupLast,
                    icon = if (settings.startupMode == StartupMode.LAST_PAGE) Icons.Filled.Check else null,
                    onClick = { onUpdateSettings { it.copy(startupMode = StartupMode.LAST_PAGE) } },
                ),
            ),
        )

        SettingsDialog.SCALE -> ModalMenu(
            title = strings.pageScale,
            onDismiss = { dialog = null },
            items = listOf(0, 50, 75, 100, 125, 150, 175, 200).map { scale ->
                MenuItem(
                    label = if (scale == 0) strings.fitToWidth else "$scale%",
                    icon = if (settings.pageScale == scale) Icons.Filled.Check else null,
                    onClick = { onUpdateSettings { it.copy(pageScale = scale) } },
                )
            },
        )

        SettingsDialog.COOKIES -> ModalMenu(
            title = strings.cookies,
            onDismiss = { dialog = null },
            items = listOf(
                Triple(CookiePolicy.ALL, strings.cookiesAll, CookiePolicy.ALL),
                Triple(CookiePolicy.THIRD_PARTY, strings.cookiesThirdParty, CookiePolicy.THIRD_PARTY),
                Triple(CookiePolicy.BLOCK_ALL, strings.cookiesBlockAll, CookiePolicy.BLOCK_ALL),
            ).map { (policy, label) ->
                MenuItem(
                    label = label,
                    icon = if (settings.cookiePolicy == policy) Icons.Filled.Check else null,
                    onClick = { onUpdateSettings { it.copy(cookiePolicy = policy) } },
                )
            },
        )

        SettingsDialog.THEME -> ModalMenu(
            title = strings.theme,
            onDismiss = { dialog = null },
            items = listOf(
                ThemeId.BLACK_BLUE to strings.themeBlackBlue,
                ThemeId.ONE_UI to strings.themeOneUi,
            ).map { (theme, label) ->
                MenuItem(
                    label = label,
                    icon = if (settings.theme == theme) Icons.Filled.Check else null,
                    onClick = { onUpdateSettings { it.copy(theme = theme) } },
                )
            },
        )

        SettingsDialog.LANGUAGE -> ModalMenu(
            title = strings.language,
            onDismiss = { dialog = null },
            items = listOf(
                Language.SYSTEM to strings.systemLanguage,
                Language.RU to strings.russian,
                Language.EN to strings.english,
            ).map { (language, label) ->
                MenuItem(
                    label = label,
                    icon = if (settings.language == language) Icons.Filled.Check else null,
                    onClick = { onUpdateSettings { it.copy(language = language) } },
                )
            },
        )

        null -> Unit
    }

    if (exitConfirm) {
        ConfirmDialog(
            title = strings.exitPrivateConfirm,
            message = strings.privateModeSubtitle,
            confirmText = strings.exitShort,
            onDismiss = { exitConfirm = false },
            onConfirm = onExitPrivate,
        )
    }
}
