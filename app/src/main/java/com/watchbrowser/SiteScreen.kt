package com.watchbrowser

import android.content.Intent
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

@Composable
fun SiteScreen(
    activity: BrowserActivity,
    controller: BrowserController,
    container: AppContainer,
    settings: SettingsData,
    isPrivate: Boolean,
    bookmarks: List<BookmarkEntity>,
    panelOpen: Boolean,
    onPanelOpenChange: (Boolean) -> Unit,
    findVisible: Boolean,
    onFindVisibleChange: (Boolean) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAddress: (String) -> Unit,
    onAddBookmark: () -> Unit,
    onBookmarkOptions: (BookmarkEntity) -> Unit,
    onEditBookmark: (BookmarkEntity) -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val tab = controller.activeTab ?: return
    val pageError = tab.error
    val currentUrl = tab.url.orEmpty()
    val secure = currentUrl.startsWith("https://", ignoreCase = true)
    val desktop = controller.effectiveDesktop(hostOf(currentUrl))
    val adblock = controller.effectiveAdblock(hostOf(currentUrl))
    val bookmarked = remember(bookmarks, currentUrl) {
        if (currentUrl.isBlank()) null
        else bookmarks.firstOrNull { normalizeUrl(it.url) == normalizeUrl(currentUrl) }
    }
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    var moreOpen by remember(tab.id) { mutableStateOf(false) }
    var errorFlash by remember(tab.id) { mutableStateOf(false) }

    LaunchedEffect(tab.id, pageError) {
        if (pageError != null) {
            errorFlash = true
            delay(900)
            errorFlash = false
        } else {
            errorFlash = false
        }
    }

    LaunchedEffect(tab.id, pageError, panelOpen, findVisible, controller.resumed) {
        // The GeckoView surface is a separate native layer; disable it while a Compose overlay
        // is open or the watch is paused so taps cannot reach links and timers stop.
        controller.activeTab?.geckoView?.isEnabled =
            controller.resumed && pageError == null && !panelOpen && !findVisible
    }

    val hostView = remember(controller) { FrameLayout(activity) }
    DisposableEffect(controller, hostView) {
        controller.bindHost(hostView)
        onDispose { controller.unbindHost(hostView) }
    }

    fun shareCurrent() {
        val url = currentUrl
        if (url.isBlank()) return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra(Intent.EXTRA_SUBJECT, tab.title.ifBlank { hostOf(url) })
        }
        val chooser = Intent.createChooser(send, strings.share)
        runCatching { activity.startActivity(chooser) }
            .onFailure { onToast(strings.noAppForLink) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val side = minOf(maxWidth, maxHeight) * 0.70f
        val gearTouch = 44.dp
        val gearCenterY = maxHeight / 2f + side / 2f + 18.dp
        val gearX = (maxWidth - gearTouch) / 2f
        val gearY = gearCenterY - gearTouch / 2f

        Box(
            modifier = Modifier
                .size(side)
                .align(Alignment.Center)
                .clipToBounds()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { hostView },
                modifier = Modifier.fillMaxSize(),
            )
            if (pageError != null) {
                PageErrorOverlay(
                    error = pageError,
                    onRetry = { controller.retry() },
                    onStart = {
                        onPanelOpenChange(false)
                        onFindVisibleChange(false)
                        controller.showStart(tab)
                    },
                )
            } else if (findVisible) {
                FindBar(
                    controller = controller,
                    tab = tab,
                    onClose = {
                        controller.closeFind()
                        onFindVisibleChange(false)
                        keyboard?.hide()
                    },
                )
            }
        }

        if (!imeVisible && !panelOpen) {
            GearIndicator(
                tab = tab,
                isPrivate = isPrivate,
                errorFlash = errorFlash,
                onClick = { onPanelOpenChange(true) },
                modifier = Modifier.offset(x = gearX, y = gearY),
            )
        }

        if (panelOpen) {
            ControlPanel(
                controller = controller,
                settings = settings,
                tab = tab,
                isPrivate = isPrivate,
                activeTabs = controller.tabs.size,
                bookmarked = bookmarked,
                secure = secure,
                desktop = desktop,
                onDismiss = { onPanelOpenChange(false) },
                onOpenAddress = { onOpenAddress(tab.url.orEmpty()) },
                onMore = { moreOpen = true },
                onOpenSearch = onOpenSearch,
                onOpenTabs = onOpenTabs,
                onOpenSettings = onOpenSettings,
                onAddBookmark = onAddBookmark,
                onBookmarkOptions = onBookmarkOptions,
            )
        }
    }

    if (moreOpen) {
        ModalMenu(
            title = strings.more,
            onDismiss = { moreOpen = false },
            items = buildList {
                add(MenuItem(
                    label = strings.findInPage,
                    icon = Icons.Filled.Search,
                    onClick = {
                        onPanelOpenChange(false)
                        onFindVisibleChange(true)
                    },
                ))
                add(MenuItem(
                    label = if (desktop) strings.mobileMode else strings.desktopMode,
                    icon = Icons.Filled.DesktopWindows,
                    onClick = { controller.toggleDesktopForCurrentSite() },
                ))
                add(MenuItem(
                    label = if (adblock) strings.disableAdblockHere else strings.enableAdblockHere,
                    icon = Icons.Filled.Block,
                    onClick = { controller.toggleAdblockForCurrentSite() },
                ))
                add(MenuItem(
                    label = strings.downloads,
                    icon = Icons.Filled.Download,
                    onClick = {
                        onPanelOpenChange(false)
                        onOpenDownloads()
                    },
                ))
                add(MenuItem(
                    label = strings.share,
                    icon = Icons.Filled.Share,
                    onClick = { shareCurrent() },
                ))
                add(MenuItem(
                    label = strings.copyLink,
                    icon = Icons.Filled.ContentCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(currentUrl))
                        onToast(strings.linkCopied)
                    },
                ))
            },
            footer = {
                WatchText(
                    hostOf(currentUrl),
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                    size = 8.5.sp,
                    color = palette.secondary,
                    maxLines = 1,
                    align = TextAlign.Center,
                )
            },
        )
    }
}

@Composable
private fun GearIndicator(
    tab: BrowserTab,
    isPrivate: Boolean,
    errorFlash: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val strings = LocalStrings.current
    Box(
        modifier = modifier
            .size(44.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = strings.openPanel },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(36.dp)) {
            drawCircle(color = palette.elevated, radius = 14.dp.toPx())
            if (isPrivate) {
                drawCircle(
                    color = palette.privateColor,
                    radius = 15.5.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            if (tab.loading) {
                val stroke = 1.4.dp.toPx()
                val sweep = (tab.progress.coerceIn(0, 100) / 100f) * 360f
                if (sweep > 0f) {
                    drawArc(
                        color = palette.accent,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            if (errorFlash) {
                drawCircle(
                    color = palette.error,
                    radius = 16.5.dp.toPx(),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }
        }
        WatchIcon(
            Icons.Filled.Settings,
            description = null,
            tint = if (isPrivate) palette.privateColor else palette.text,
            size = 15.dp,
        )
    }
}

@Composable
private fun ControlPanel(
    controller: BrowserController,
    settings: SettingsData,
    tab: BrowserTab,
    isPrivate: Boolean,
    activeTabs: Int,
    bookmarked: BookmarkEntity?,
    secure: Boolean,
    desktop: Boolean,
    onDismiss: () -> Unit,
    onOpenAddress: () -> Unit,
    onMore: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddBookmark: () -> Unit,
    onBookmarkOptions: (BookmarkEntity) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val addressTop = maxHeight * 0.166f
        val actionsTop = maxHeight * 0.335f
        val settingsTop = maxHeight * 0.825f

        Box(
            Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(role = Role.Button, onClick = onDismiss)
        )

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = addressTop)
                .width(168.dp)
                .height(36.dp)
        ) {
            PanelAddress(
                tab = tab,
                secure = secure,
                onAddress = {
                    onDismiss()
                    onOpenAddress()
                },
                onMore = onMore,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = actionsTop)
                .width(168.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PanelAction(
                    icon = Icons.Filled.Home,
                    description = strings.home,
                    onClick = {
                        val home = settings.homePage
                        if (home != null) controller.navigate(tab, home) else controller.showStart(tab)
                        onDismiss()
                    },
                )
                PanelAction(
                    icon = Icons.Filled.Search,
                    description = strings.openSearch,
                    onClick = onOpenSearch,
                )
                PanelAction(
                    icon = Icons.Filled.Star,
                    description = if (bookmarked == null) strings.addBookmark else strings.removeBookmark,
                    tint = if (bookmarked != null) palette.accent else palette.text,
                    container = if (bookmarked != null) palette.accent.copy(alpha = 0.18f) else palette.elevated,
                    onClick = {
                        if (bookmarked == null) onAddBookmark() else onBookmarkOptions(bookmarked)
                    },
                )
                PanelAction(
                    icon = Icons.Filled.Tab,
                    description = strings.openTabs,
                    badge = activeTabs.toString(),
                    badgeColor = if (isPrivate) palette.privateColor else palette.accent,
                    onClick = onOpenTabs,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PanelAction(
                    icon = Icons.Filled.ArrowBack,
                    description = strings.back,
                    enabled = tab.canGoBack,
                    onClick = {
                        if (controller.goBackPage()) onDismiss()
                    },
                )
                PanelAction(
                    icon = if (tab.loading) Icons.Filled.Stop else Icons.Filled.Refresh,
                    description = if (tab.loading) strings.stop else strings.reload,
                    onClick = {
                        controller.reloadOrStop()
                        onDismiss()
                    },
                )
                PanelAction(
                    icon = Icons.Filled.ArrowForward,
                    description = strings.forward,
                    enabled = tab.canGoForward,
                    onClick = {
                        if (controller.goForwardPage()) onDismiss()
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PanelAction(
                    icon = Icons.Filled.ZoomOut,
                    description = strings.zoomOut,
                    enabled = tab.zoomPercent > 50,
                    onClick = { controller.changeZoom(-10) },
                    onLongClick = { controller.resetZoom() },
                )
                PanelAction(
                    icon = Icons.Filled.Close,
                    description = strings.closeTab,
                    onClick = {
                        onDismiss()
                        controller.closeActiveTab()
                    },
                )
                PanelAction(
                    icon = Icons.Filled.ZoomIn,
                    description = strings.zoomIn,
                    enabled = tab.zoomPercent < 250,
                    onClick = { controller.changeZoom(10) },
                    onLongClick = { controller.resetZoom() },
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = settingsTop)
                .width(148.dp)
                .height(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircleIconButton(
                icon = Icons.Filled.Settings,
                description = strings.openSettings,
                onClick = onOpenSettings,
                visualSize = 29.dp,
                iconSize = 16.dp,
                containerColor = palette.elevated,
                borderColor = palette.divider,
                touchSize = 44.dp,
            )
            if (isPrivate) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(palette.privateColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    WatchIcon(
                        Icons.Filled.VisibilityOff,
                        strings.privateMode,
                        tint = palette.privateColor,
                        size = 11.dp,
                    )
                }
            }
            if (desktop) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .height(18.dp)
                        .width(25.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    WatchText(
                        strings.desktopBadge,
                        size = 7.5.sp,
                        color = palette.accent,
                        weight = FontWeight.Bold,
                        maxLines = 1,
                        align = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelAddress(
    tab: BrowserTab,
    secure: Boolean,
    onAddress: () -> Unit,
    onMore: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.elevated)
            .border(1.dp, palette.divider, RoundedCornerShape(18.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(role = Role.Button, onClick = onAddress)
                .padding(start = 9.dp, end = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WatchIcon(
                if (secure) Icons.Filled.Lock else Icons.Filled.Warning,
                description = if (secure) strings.secure else strings.notSecure,
                tint = if (secure) palette.success else palette.error,
                size = 11.dp,
            )
            Spacer(Modifier.width(5.dp))
            val addressText = tab.url
                ?.removePrefix("https://")
                ?.removePrefix("http://")
                .orEmpty()
                .ifBlank { strings.pageAddress }
            if (secure) {
                WatchText(
                    text = addressText,
                    modifier = Modifier.weight(1f),
                    size = 8.5.sp,
                    color = palette.text,
                    weight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Column(Modifier.weight(1f)) {
                    WatchText(
                        strings.notSecure,
                        size = 7.sp,
                        color = palette.error,
                        weight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    WatchText(
                        text = addressText,
                        size = 8.5.sp,
                        color = palette.text,
                        weight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight()
                .clickable(role = Role.Button, onClick = onMore)
                .semantics { contentDescription = strings.more },
            contentAlignment = Alignment.Center,
        ) {
            WatchIcon(
                Icons.Filled.MoreVert,
                description = null,
                tint = palette.secondary,
                size = 15.dp,
            )
        }
    }
}

@Composable
private fun PanelAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    tint: Color = LocalPalette.current.text,
    container: Color = LocalPalette.current.elevated,
    badge: String? = null,
    badgeColor: Color = LocalPalette.current.accent,
) {
    val palette = LocalPalette.current
    Box(
        modifier = modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .pointerInput(enabled, onLongClick) {
                detectTapGestures(
                    onTap = { if (enabled) onClick() },
                    onLongPress = { if (enabled) onLongClick?.invoke() },
                )
            }
            .semantics {
                contentDescription = description
                role = Role.Button
                if (enabled) {
                    onClick(label = description) {
                        onClick()
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            WatchIcon(icon, null, tint = tint, size = 15.dp)
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                WatchText(
                    badge.take(2),
                    size = 8.sp,
                    color = Color.White,
                    weight = FontWeight.Bold,
                    maxLines = 1,
                    align = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun FindBar(
    controller: BrowserController,
    tab: BrowserTab,
    onClose: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    LaunchedEffect(query) {
        delay(220)
        controller.findInPage(query)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .border(1.dp, palette.divider)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(32.dp).padding(start = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    WatchText(
                        strings.find,
                        size = 9.5.sp,
                        color = palette.secondary,
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                            if (enter && event.type == KeyEventType.KeyDown) {
                                controller.findNext(true)
                                true
                            } else {
                                false
                            }
                        },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = palette.text,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { controller.findNext(true) },
                    ),
                )
            }
            FindIconButton(
                icon = Icons.Filled.Close,
                description = strings.closeSearch,
                onClick = onClose,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.divider))
        Row(
            modifier = Modifier.fillMaxWidth().height(24.dp).padding(start = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WatchText(
                if (tab.findTotal == 0) strings.noMatches
                else strings.matchCounter(tab.findOrdinal, tab.findTotal),
                modifier = Modifier.weight(1f),
                size = 8.sp,
                color = palette.secondary,
                maxLines = 1,
            )
            FindIconButton(
                icon = Icons.Filled.KeyboardArrowUp,
                description = strings.previousMatch,
                onClick = { controller.findNext(false) },
            )
            FindIconButton(
                icon = Icons.Filled.KeyboardArrowDown,
                description = strings.nextMatch,
                onClick = { controller.findNext(true) },
            )
        }
    }
}

@Composable
private fun FindIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        WatchIcon(icon, description, tint = palette.secondary, size = 14.dp)
    }
}

@Composable
private fun PageErrorOverlay(
    error: PageError,
    onRetry: () -> Unit,
    onStart: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val title = when (error.kind) {
        PageErrorKind.NO_INTERNET -> strings.noInternet
        PageErrorKind.SSL -> strings.sslFailed
        PageErrorKind.STOPPED -> strings.pageStopped
        PageErrorKind.CRASHED -> strings.webViewCrashed
        PageErrorKind.LOAD_FAILED -> strings.pageLoadFailed
    }
    val message = when (error.kind) {
        PageErrorKind.NO_INTERNET -> strings.netErrorText
        PageErrorKind.SSL -> strings.sslErrorText
        PageErrorKind.STOPPED, PageErrorKind.CRASHED -> strings.stoppedText
        PageErrorKind.LOAD_FAILED -> strings.generalErrorText
    }
    val detail = when {
        error.code in 100..599 -> "HTTP ${error.code}"
        error.code != 0 -> "(${error.code})"
        else -> hostOf(error.url)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 11.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WatchText(
            title,
            size = 12.5.sp,
            color = palette.text,
            weight = FontWeight.Bold,
            maxLines = 2,
            align = TextAlign.Center,
        )
        Spacer(Modifier.height(3.dp))
        WatchText(
            detail,
            size = 8.5.sp,
            color = palette.secondary,
            maxLines = 1,
            align = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        WatchText(
            message,
            size = 8.5.sp,
            color = palette.secondary,
            maxLines = 4,
            align = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActionPill(
                text = strings.back,
                onClick = onStart,
                modifier = Modifier.weight(1f),
                containerColor = palette.elevated,
                contentColor = palette.text,
                height = 30.dp,
                fontSize = 9.5.sp,
            )
            ActionPill(
                text = strings.retry,
                onClick = onRetry,
                modifier = Modifier.weight(1f),
                containerColor = palette.accent,
                contentColor = Color.White,
                height = 30.dp,
                fontSize = 9.5.sp,
            )
        }
    }
}
