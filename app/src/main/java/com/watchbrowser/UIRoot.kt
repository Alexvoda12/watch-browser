package com.watchbrowser

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInNew
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface Route {
    data object Search : Route
    data object Tabs : Route
    data object Settings : Route
    data object Bookmarks : Route
    data object History : Route
    data object Downloads : Route
    data object Passwords : Route
    data object ClearData : Route
    data object About : Route
    data class AddressEditor(val initial: String) : Route
    data object SearchInput : Route
    data class HomePageEditor(val initial: String) : Route
    data class BookmarkEdit(val id: Long?) : Route
}

@Composable
fun WatchBrowserRoot(
    activity: BrowserActivity,
    controller: BrowserController,
    container: AppContainer,
    isPrivate: Boolean,
) {
    val settings by container.settings.state.collectAsState()
    val lang = resolveLang(settings.language)
    WatchTheme(theme = settings.theme, lang = lang) {
        val strings = LocalStrings.current
        val palette = LocalPalette.current
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        val keyboard = LocalSoftwareKeyboardController.current
        val clipboard = LocalClipboardManager.current
        val imeVisible = WindowInsets.ime.getBottom(density) > 0

        val navStack = remember { mutableStateListOf<Route>() }
        var panelOpen by remember { mutableStateOf(false) }
        var findVisible by remember { mutableStateOf(false) }
        var enginePicker by remember { mutableStateOf(false) }
        var pendingDownload by remember { mutableStateOf<PendingDownload?>(null) }
        var externalPrompt by remember { mutableStateOf<String?>(null) }
        var linkMenu by remember { mutableStateOf<LinkHit?>(null) }
        var bookmarkOptions by remember { mutableStateOf<BookmarkEntity?>(null) }
        var toastMessage by remember { mutableStateOf<String?>(null) }
        var toastSequence by remember { mutableIntStateOf(0) }

        val bookmarks by container.bookmarks.all.collectAsState(initial = emptyList())
        val activeId = controller.activeId
        val tab = controller.activeTab
        val baseIsStart = tab == null || tab.showStart || !tab.hasPage

        fun showToast(message: String) {
            toastMessage = message
            toastSequence++
        }

        fun closeTopRoute() {
            if (navStack.isNotEmpty()) navStack.removeAt(navStack.lastIndex)
        }

        fun openRoute(route: Route) {
            panelOpen = false
            findVisible = false
            navStack.add(route)
        }

        fun openUrlInBrowser(url: String) {
            panelOpen = false
            findVisible = false
            navStack.clear()
            controller.navigate(controller.activeTab, url)
        }

        fun resolveAndOpen(raw: String) {
            val target = UrlTarget.resolve(raw, settings.searchEngine)
            if (target.query != null) {
                openUrlInBrowser(settings.searchEngine.queryUrl(target.query))
                return
            }
            val url = target.url ?: return
            val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()
            when (scheme) {
                "http", "https" -> {
                    if (isHttpUrl(url)) openUrlInBrowser(url) else showToast(strings.invalidUrl)
                }
                "javascript", "file", "content", "intent", "about", "data", "blob" -> {
                    showToast(strings.linkBlocked)
                }
                null -> showToast(strings.invalidUrl)
                else -> {
                    externalPrompt = url
                }
            }
        }

        LaunchedEffect(settings) {
            controller.applySettings(settings)
        }

        LaunchedEffect(controller.sessionRevision) {
            if (!isPrivate) {
                delay(550)
                activity.saveSession(controller.snapshot())
            }
        }

        LaunchedEffect(toastSequence) {
            if (toastMessage != null) {
                delay(1900)
                toastMessage = null
            }
        }

        DisposableEffect(controller) {
            controller.onToast = { showToast(it) }
            controller.onDownloadRequest = { pendingDownload = it }
            controller.onExternalRequest = { externalPrompt = it }
            controller.onLinkLongPress = { linkMenu = it }
            controller.onPrivateEmptied = { activity.finishPrivateSession() }
            onDispose {
                controller.onToast = null
                controller.onDownloadRequest = null
                controller.onExternalRequest = null
                controller.onLinkLongPress = null
                controller.onPrivateEmptied = null
            }
        }

        BackHandler {
            if (imeVisible) {
                keyboard?.hide()
                return@BackHandler
            }
            if (findVisible) {
                findVisible = false
                controller.closeFind()
                return@BackHandler
            }
            if (panelOpen) {
                panelOpen = false
                return@BackHandler
            }
            if (navStack.isNotEmpty()) {
                navStack.removeAt(navStack.lastIndex)
                return@BackHandler
            }
            if (baseIsStart) {
                val current = controller.activeTab
                if (current != null && current.hasPage) {
                    controller.showPage(current)
                } else {
                    activity.finishBrowser()
                }
                return@BackHandler
            }
            if (controller.goBackPage()) return@BackHandler
            val current = controller.activeTab
            if (current != null && current.hasPage) {
                controller.showStart(current)
            } else {
                activity.finishBrowser()
            }
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val route = navStack.lastOrNull()
            when (route) {
                null -> {
                    if (baseIsStart) {
                        StartScreen(
                            controller = controller,
                            container = container,
                            settings = settings,
                            isPrivate = isPrivate,
                            onSearch = { openRoute(Route.Search) },
                            onTabs = { openRoute(Route.Tabs) },
                            onSettings = { openRoute(Route.Settings) },
                            onOpenBookmark = { bookmark ->
                                openUrlInBrowser(bookmark.url)
                            },
                            onOpenBookmarkInNewTab = { bookmark ->
                                navStack.clear()
                                panelOpen = false
                                controller.openInNewTab(bookmark.url)
                            },
                            onEditBookmark = { bookmark ->
                                openRoute(Route.BookmarkEdit(bookmark.id))
                            },
                            onToast = { showToast(it) },
                        )
                    } else {
                        SiteScreen(
                            activity = activity,
                            controller = controller,
                            container = container,
                            settings = settings,
                            isPrivate = isPrivate,
                            bookmarks = bookmarks,
                            panelOpen = panelOpen,
                            onPanelOpenChange = { panelOpen = it },
                            findVisible = findVisible,
                            onFindVisibleChange = { findVisible = it },
                            onOpenSearch = { openRoute(Route.Search) },
                            onOpenTabs = { openRoute(Route.Tabs) },
                            onOpenSettings = { openRoute(Route.Settings) },
                            onOpenDownloads = { openRoute(Route.Downloads) },
                            onOpenAddress = { initial ->
                                openRoute(Route.AddressEditor(initial))
                            },
                            onAddBookmark = {
                                val currentTab = controller.activeTab
                                val currentUrl = currentTab?.url
                                if (currentTab != null && isHttpUrl(currentUrl)) {
                                    scope.launch {
                                        val id = container.bookmarks.add(
                                            currentUrl!!,
                                            currentTab.title.ifBlank { hostOf(currentUrl) },
                                            currentTab.favicon
                                        )
                                        showToast(
                                            if (id != null) strings.bookmarkAdded else strings.duplicateBookmark
                                        )
                                    }
                                }
                            },
                            onBookmarkOptions = { bookmarkOptions = it },
                            onEditBookmark = { bookmark ->
                                openRoute(Route.BookmarkEdit(bookmark.id))
                            },
                            onToast = { showToast(it) },
                        )
                    }
                }
                is Route.Search -> {
                    SearchScreen(
                        settings = settings,
                        onBack = { closeTopRoute() },
                        onPickEngine = { enginePicker = true },
                        onVoiceResult = { resolveAndOpen(it) },
                        onEnterText = { openRoute(Route.SearchInput) },
                    )
                }
                is Route.Tabs -> {
                    TabsScreen(
                        controller = controller,
                        isPrivate = isPrivate,
                        onBack = { closeTopRoute() },
                        onNewTab = {
                            if (controller.newTab(activate = true) != null) {
                                navStack.clear()
                                panelOpen = false
                            }
                        },
                        onSelect = { id ->
                            controller.selectTab(id)
                            navStack.clear()
                            panelOpen = false
                        },
                        onClose = { controller.closeTab(it) },
                        onPrivateMode = {
                            navStack.clear()
                            panelOpen = false
                            activity.startPrivateSession()
                        },
                        onExitPrivate = { activity.finishPrivateSession() },
                    )
                }
                is Route.Settings -> {
                    SettingsScreen(
                        settings = settings,
                        isPrivate = isPrivate,
                        onBack = { closeTopRoute() },
                        onUpdateSettings = { transform -> container.settings.update(transform) },
                        onPickEngine = { enginePicker = true },
                        onOpenBookmarks = { openRoute(Route.Bookmarks) },
                        onOpenHistory = { openRoute(Route.History) },
                        onOpenDownloads = { openRoute(Route.Downloads) },
                        onOpenPasswords = { openRoute(Route.Passwords) },
                        onOpenClearData = { openRoute(Route.ClearData) },
                        onOpenAbout = { openRoute(Route.About) },
                        onEditHomePage = { initial -> openRoute(Route.HomePageEditor(initial)) },
                        onExitPrivate = {
                            navStack.clear()
                            activity.finishPrivateSession()
                        },
                    )
                }
                is Route.Bookmarks -> {
                    BookmarksScreen(
                        container = container,
                        onBack = { closeTopRoute() },
                        onOpen = { bookmark -> openUrlInBrowser(bookmark.url) },
                        onOpenInNewTab = { bookmark ->
                            navStack.clear()
                            controller.openInNewTab(bookmark.url)
                        },
                        onEdit = { bookmark -> openRoute(Route.BookmarkEdit(bookmark.id)) },
                        onAdd = { openRoute(Route.BookmarkEdit(null)) },
                        onToast = { showToast(it) },
                    )
                }
                is Route.History -> {
                    HistoryScreen(
                        container = container,
                        onBack = { closeTopRoute() },
                        onOpen = { entry -> openUrlInBrowser(entry.url) },
                        onToast = { showToast(it) },
                    )
                }
                is Route.Downloads -> {
                    DownloadsScreen(
                        activity = activity,
                        container = container,
                        onBack = { closeTopRoute() },
                        onToast = { showToast(it) },
                    )
                }
                is Route.Passwords -> {
                    if (!isPrivate) {
                        PasswordsScreen(
                            container = container,
                            onBack = { closeTopRoute() },
                            onToast = { showToast(it) },
                        )
                    }
                }
                is Route.ClearData -> {
                    ClearDataScreen(
                        activity = activity,
                        container = container,
                        controller = controller,
                        isPrivate = isPrivate,
                        onBack = { closeTopRoute() },
                        onDone = {
                            closeTopRoute()
                            showToast(strings.dataCleared)
                        },
                        onToast = { showToast(it) },
                    )
                }
                is Route.About -> {
                    AboutScreen(container = container, onBack = { closeTopRoute() })
                }
                is Route.AddressEditor -> {
                    SingleInputScreen(
                        title = strings.address,
                        initial = "",
                        hint = route.initial.ifBlank { strings.addressEditorHint },
                        confirmText = strings.go,
                        onBack = { closeTopRoute() },
                        onConfirm = { value ->
                            resolveAndOpen(value)
                        },
                    )
                }
                is Route.SearchInput -> {
                    SingleInputScreen(
                        title = strings.webSearch,
                        initial = "",
                        hint = strings.searchPlaceholder,
                        confirmText = strings.find,
                        engineLabel = settings.searchEngine.label,
                        onBack = { closeTopRoute() },
                        onConfirm = { value ->
                            resolveAndOpen(value)
                        },
                    )
                }
                is Route.HomePageEditor -> {
                    SingleInputScreen(
                        title = strings.settingsHomePage,
                        initial = route.initial,
                        hint = "https://",
                        confirmText = strings.save,
                        onBack = { closeTopRoute() },
                        onConfirm = { value ->
                            val url = value.trim()
                            if (isHttpUrl(url)) {
                                container.settings.update { it.copy(homePage = url) }
                                closeTopRoute()
                            } else {
                                showToast(strings.invalidUrl)
                            }
                        },
                    )
                }
                is Route.BookmarkEdit -> {
                    val bookmark = route.id?.let { id -> bookmarks.firstOrNull { it.id == id } }
                    BookmarkEditScreen(
                        container = container,
                        bookmark = bookmark,
                        onBack = { closeTopRoute() },
                        onSaved = {
                            closeTopRoute()
                            showToast(strings.bookmarkAdded)
                        },
                        onToast = { showToast(it) },
                    )
                }
            }

            if (enginePicker) {
                ModalMenu(
                    title = strings.chooseSearchEngine,
                    onDismiss = { enginePicker = false },
                    items = SearchEngine.entries.map { engine ->
                        MenuItem(
                            label = engine.label,
                            icon = if (settings.searchEngine == engine) Icons.Filled.Check else null,
                            onClick = {
                                container.settings.update { it.copy(searchEngine = engine) }
                            },
                        )
                    },
                )
            }

            val optionBookmark = bookmarkOptions
            if (optionBookmark != null) {
                ModalMenu(
                    title = optionBookmark.title.ifBlank { hostOf(optionBookmark.url) },
                    onDismiss = { bookmarkOptions = null },
                    items = listOf(
                        MenuItem(
                            label = strings.editBookmark,
                            icon = Icons.Filled.Edit,
                            onClick = { openRoute(Route.BookmarkEdit(optionBookmark.id)) },
                        ),
                        MenuItem(
                            label = strings.removeBookmark,
                            icon = Icons.Filled.Delete,
                            enabled = true,
                            destructive = true,
                            onClick = {
                                scope.launch {
                                    container.bookmarks.remove(optionBookmark)
                                    showToast(strings.bookmarkRemoved)
                                }
                            },
                        ),
                    ),
                )
            }

            val link = linkMenu
            if (link != null) {
                val canNewTab = controller.tabs.size < (if (isPrivate) 3 else 5)
                ModalMenu(
                    title = hostOf(link.url),
                    onDismiss = { linkMenu = null },
                    items = buildList {
                        add(MenuItem(
                            label = strings.open,
                            icon = Icons.Filled.OpenInNew,
                            onClick = { openUrlInBrowser(link.url) },
                        ))
                        add(MenuItem(
                            label = strings.openInNewTab,
                            icon = Icons.Filled.OpenInNew,
                            enabled = canNewTab,
                            onClick = {
                                navStack.clear()
                                controller.openInNewTab(link.url)
                            },
                        ))
                        if (link.likelyDownload) {
                            add(MenuItem(
                                label = strings.downloadFile,
                                icon = Icons.Filled.Download,
                                onClick = { controller.requestDownloadForUrl(link.url) },
                            ))
                        }
                        add(MenuItem(
                            label = strings.copyLink,
                            icon = Icons.Filled.ContentCopy,
                            onClick = {
                                clipboard.setText(AnnotatedString(link.url))
                                showToast(strings.linkCopied)
                            },
                        ))
                    },
                    footer = if (!canNewTab) {
                        {
                            WatchText(
                                strings.limitMessage(isPrivate),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                size = 8.5.sp,
                                color = palette.secondary,
                                maxLines = 2,
                            )
                        }
                    } else null,
                )
            }

            val permission = controller.pendingPermission
            if (permission != null) {
                val labels = permission.resources
                    .map { controller.permissionLabel(it) }
                    .distinct()
                    .joinToString(", ")
                ModalScrim(onDismiss = { controller.resolvePermission(false) }) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WatchText(
                            strings.sitePermissionRequest,
                            size = 12.5.sp,
                            weight = FontWeight.Bold,
                            maxLines = 2,
                            align = TextAlign.Center,
                        )
                        Spacer(Modifier.height(3.dp))
                        WatchText(
                            permission.host,
                            size = 10.sp,
                            color = palette.secondary,
                            maxLines = 1,
                            align = TextAlign.Center,
                        )
                        Spacer(Modifier.height(5.dp))
                        WatchText(
                            labels,
                            size = 10.5.sp,
                            color = palette.accent,
                            maxLines = 2,
                            align = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        WatchText(
                            strings.rememberChoice,
                            size = 8.sp,
                            color = palette.secondary,
                            align = TextAlign.Center,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(9.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            ActionPill(
                                text = strings.block,
                                onClick = { controller.resolvePermission(false) },
                                modifier = Modifier.weight(1f),
                                containerColor = palette.elevated,
                                contentColor = palette.text,
                                height = 34.dp,
                                fontSize = 11.sp,
                            )
                            ActionPill(
                                text = strings.allow,
                                onClick = { controller.resolvePermission(true) },
                                modifier = Modifier.weight(1f),
                                containerColor = palette.accent,
                                contentColor = Color.White,
                                height = 34.dp,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }

            val savePassword = controller.pendingPasswordSave
            if (savePassword != null) {
                val message = buildString {
                    append(savePassword.host)
                    if (savePassword.username.isNotBlank()) {
                        append("\n")
                        append(savePassword.username)
                    }
                }
                ConfirmDialog(
                    title = if (savePassword.update) strings.updatePassword else strings.savePassword,
                    message = message,
                    confirmText = if (savePassword.update) strings.update else strings.save,
                    destructive = false,
                    onDismiss = { controller.dismissPasswordSave() },
                    onConfirm = { controller.savePassword(savePassword) },
                )
            }

            val external = externalPrompt
            if (external != null) {
                ConfirmDialog(
                    title = strings.externalLink,
                    message = external,
                    confirmText = strings.openAction,
                    destructive = false,
                    onDismiss = { externalPrompt = null },
                    onConfirm = {
                        activity.openExternalUrl(external)
                        externalPrompt = null
                    },
                )
            }

            val download = pendingDownload
            if (download != null) {
                DownloadConfirmDialog(
                    request = download,
                    strings = strings,
                    onDismiss = { pendingDownload = null },
                    onConfirm = {
                        val ok = if (container.downloads.canAddDownload()) {
                            container.downloads.enqueue(download)
                        } else {
                            showToast(strings.downloadLimit)
                            false
                        }
                        pendingDownload = null
                        if (ok) showToast(strings.downloadStarted)
                        else if (container.downloads.canAddDownload()) showToast(strings.downloadFailed)
                    },
                )
            }

            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 40.dp)
                    .widthIn(max = 160.dp)
                    .heightIn(min = 28.dp, max = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xF014161A))
                    .border(1.dp, palette.divider, RoundedCornerShape(14.dp)),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                ) {
                    WatchText(
                        text = toastMessage.orEmpty(),
                        size = 11.sp,
                        color = Color.White,
                        maxLines = 2,
                        align = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadConfirmDialog(
    request: PendingDownload,
    strings: Strings,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalPalette.current
    ModalScrim(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            WatchText(
                strings.downloadConfirm,
                size = 12.5.sp,
                weight = FontWeight.Bold,
                align = TextAlign.Center,
                maxLines = 2,
            )
            Spacer(Modifier.height(5.dp))
            WatchText(
                request.fileName,
                size = 10.5.sp,
                color = palette.text,
                align = TextAlign.Center,
                maxLines = 2,
            )
            WatchText(
                if (request.contentLength > 0) formatBytes(request.contentLength) else strings.unknownSize,
                size = 9.sp,
                color = palette.secondary,
                align = TextAlign.Center,
                maxLines = 1,
            )
            if (request.isInsecure) {
                Spacer(Modifier.height(4.dp))
                WatchText(
                    strings.insecureDownload,
                    size = 8.5.sp,
                    color = palette.error,
                    align = TextAlign.Center,
                    maxLines = 3,
                )
            }
            if (request.isPrivate) {
                Spacer(Modifier.height(4.dp))
                WatchText(
                    strings.privateDownloadWarning,
                    size = 8.5.sp,
                    color = palette.privateColor,
                    align = TextAlign.Center,
                    maxLines = 3,
                )
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ActionPill(
                    text = strings.cancel,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    containerColor = palette.elevated,
                    contentColor = palette.text,
                    height = 34.dp,
                    fontSize = 11.sp,
                )
                ActionPill(
                    text = strings.download,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    containerColor = palette.accent,
                    contentColor = Color.White,
                    height = 34.dp,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
