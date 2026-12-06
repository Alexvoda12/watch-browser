package com.watchbrowser

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Date

@Composable
fun StartScreen(
    controller: BrowserController,
    container: AppContainer,
    settings: SettingsData,
    isPrivate: Boolean,
    onSearch: () -> Unit,
    onTabs: () -> Unit,
    onSettings: () -> Unit,
    onOpenBookmark: (BookmarkEntity) -> Unit,
    onOpenBookmarkInNewTab: (BookmarkEntity) -> Unit,
    onEditBookmark: (BookmarkEntity) -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val bookmarks by container.bookmarks.start.collectAsState(initial = emptyList())
    var actionsFor by remember { mutableStateOf<BookmarkEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<BookmarkEntity?>(null) }

    Box(Modifier.fillMaxSize()) {
        if (isPrivate) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .height(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WatchIcon(
                    Icons.Filled.VisibilityOff,
                    description = null,
                    tint = palette.privateColor,
                    size = 12.dp,
                )
                WatchText(
                    strings.privateMode,
                    size = 8.sp,
                    color = palette.privateColor,
                    weight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 44.dp)
                .width(176.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.accent)
                .clickable(role = Role.Button, onClick = onSearch)
                .semantics { contentDescription = strings.searchWith(settings.searchEngine) },
            contentAlignment = Alignment.Center,
        ) {
            WatchIcon(
                Icons.Filled.Search,
                description = null,
                tint = Color.White,
                size = 18.dp,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 14.dp),
            )
            WatchText(
                text = strings.searchWith(settings.searchEngine),
                modifier = Modifier.fillMaxWidth().padding(start = 34.dp, end = 12.dp),
                size = 12.sp,
                color = Color.White,
                weight = FontWeight.SemiBold,
                maxLines = 1,
                align = TextAlign.Center,
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 96.dp)
                .width(172.dp)
                .height(104.dp),
        ) {
            if (bookmarks.isEmpty()) {
                EmptyState(strings.noBookmarks, strings.noBookmarksHint)
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(bookmarks.take(20), key = { it.id }) { bookmark ->
                        BookmarkStartRow(
                            bookmark = bookmark,
                            onClick = { onOpenBookmark(bookmark) },
                            onLongClick = { actionsFor = bookmark },
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
                .width(120.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(
                icon = Icons.Filled.Tab,
                description = strings.tabs + ": " + strings.tabCount(controller.tabs.size),
                onClick = onTabs,
                visualSize = 28.dp,
                iconSize = 16.dp,
                containerColor = palette.elevated,
                contentColor = if (isPrivate) palette.privateColor else palette.text,
                borderColor = if (isPrivate) palette.privateColor else null,
                badge = controller.tabs.size.toString(),
                badgeColor = if (isPrivate) palette.privateColor else palette.accent,
            )
            CircleIconButton(
                icon = Icons.Filled.Settings,
                description = strings.openSettings,
                onClick = onSettings,
                visualSize = 28.dp,
                iconSize = 16.dp,
                containerColor = palette.elevated,
                contentColor = if (isPrivate) palette.privateColor else palette.text,
                borderColor = if (isPrivate) palette.privateColor else null,
            )
        }
    }

    val action = actionsFor
    if (action != null) {
        ModalMenu(
            title = action.title.ifBlank { hostOf(action.url) },
            onDismiss = { actionsFor = null },
            items = listOf(
                MenuItem(
                    label = strings.open,
                    icon = Icons.Filled.OpenInNew,
                    onClick = { onOpenBookmark(action) },
                ),
                MenuItem(
                    label = strings.openInNewTab,
                    icon = Icons.Filled.Tab,
                    enabled = controller.tabs.size < (if (isPrivate) 3 else 5),
                    onClick = { onOpenBookmarkInNewTab(action) },
                ),
                MenuItem(
                    label = strings.edit,
                    icon = Icons.Filled.Edit,
                    onClick = { onEditBookmark(action) },
                ),
                MenuItem(
                    label = strings.moveUp,
                    icon = Icons.Filled.ArrowUpward,
                    onClick = { scope.launch { container.bookmarks.move(action, true) } },
                ),
                MenuItem(
                    label = strings.moveDown,
                    icon = Icons.Filled.ArrowDownward,
                    onClick = { scope.launch { container.bookmarks.move(action, false) } },
                ),
                MenuItem(
                    label = strings.delete,
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { deleteTarget = action },
                ),
            ),
            footer = {
                WatchText(
                    strings.bookmarkCountLabel(bookmarks.size),
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                    size = 8.5.sp,
                    color = palette.secondary,
                    maxLines = 1,
                    align = TextAlign.Center,
                )
            },
        )
    }

    val toDelete = deleteTarget
    if (toDelete != null) {
        ConfirmDialog(
            title = strings.deleteEntryConfirm,
            message = toDelete.title.ifBlank { hostOf(toDelete.url) },
            confirmText = strings.delete,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                scope.launch {
                    container.bookmarks.remove(toDelete)
                    onToast(strings.bookmarkRemoved)
                }
            },
        )
    }
}

@Composable
private fun BookmarkStartRow(
    bookmark: BookmarkEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(bookmark.id) {
                detectTapGestures(onTap = { onClick() }, onLongPress = { onLongClick() })
            }
            .semantics {
                contentDescription = bookmark.title
                role = Role.Button
                onClick(label = bookmark.title) {
                    onClick()
                    true
                }
            }
            .padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Favicon(bookmark.url, bookmark.favicon, 22.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            WatchText(
                bookmark.title.ifBlank { hostOf(bookmark.url) },
                size = 13.sp,
                weight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            WatchText(
                hostOf(bookmark.url),
                size = 9.5.sp,
                color = palette.secondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun SearchScreen(
    settings: SettingsData,
    onBack: () -> Unit,
    onPickEngine: () -> Unit,
    onVoiceResult: (String) -> Unit,
    onEnterText: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val animations = LocalAnimationsEnabled.current
    val latestStrings by rememberUpdatedState(strings)
    val latestResult by rememberUpdatedState(onVoiceResult)
    val latestLang by rememberUpdatedState(settings.language)

    var listening by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    // On Wear OS Gboard registers WearRemoteInputActivity for ACTION_RECOGNIZE_SPEECH.
    // Launching that activity opens the native Gboard voice UI instead of the
    // in-app SpeechRecognizer, which looks like a foreign "custom" recogniser.
    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        listening = false
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
            if (text.isNullOrBlank()) {
                voiceError = latestStrings.couldNotRecognize
            } else {
                voiceError = null
                latestResult(text)
            }
        }
    }

    fun beginListening() {
        voiceError = null
        val tag = if (resolveLang(latestLang) == AppLang.RU) "ru-RU" else "en-US"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        listening = true
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            listening = false
            voiceError = latestStrings.speechUnavailable
        }
    }

    fun toggleVoice() {
        if (listening) {
            listening = false
            return
        }
        beginListening()
    }

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val is24 = remember { DateFormat.is24HourFormat(context) }
    val timeText = formatClock(now, is24, strings.lang)
    val lang = settings.language

    val pulse = if (listening && animations) {
        val transition = rememberInfiniteTransition(label = "mic")
        val scale by transition.animateFloat(
            initialValue = 0.97f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(700),
                repeatMode = RepeatMode.Reverse
            ),
            label = "micScale",
        )
        scale
    } else 1f

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(6.dp))
            WatchText(
                text = timeText,
                size = 24.sp,
                color = palette.text,
                weight = FontWeight.Bold,
                maxLines = 1,
                align = TextAlign.Center,
                lineHeight = 28.sp,
            )
            Spacer(Modifier.height(3.dp))

            val engineLabel = when {
                listening -> strings.listening
                voiceError != null -> voiceError!!
                else -> strings.searchWith(settings.searchEngine)
            }
            Row(
                modifier = Modifier
                    .width(136.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.elevated)
                    .border(1.dp, if (voiceError != null) palette.error else palette.divider, RoundedCornerShape(16.dp))
                    .clickable(enabled = !listening, role = Role.Button) {
                        voiceError = null
                        onPickEngine()
                    }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WatchIcon(
                    Icons.Filled.Search,
                    description = null,
                    tint = if (voiceError != null) palette.error else palette.accent,
                    size = 13.dp,
                )
                Spacer(Modifier.width(5.dp))
                WatchText(
                    engineLabel,
                    modifier = Modifier.weight(1f),
                    size = 9.5.sp,
                    color = if (voiceError != null) palette.error else palette.text,
                    weight = FontWeight.SemiBold,
                    maxLines = 1,
                    align = TextAlign.Center,
                )
                WatchIcon(
                    Icons.Filled.KeyboardArrowDown,
                    description = strings.chooseSearchEngine,
                    tint = palette.secondary,
                    size = 14.dp,
                )
            }

            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = { toggleVoice() })
                    .semantics { contentDescription = strings.permissionMicrophone },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.16f))
                )
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(if (listening) palette.accentPressed else palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    WatchIcon(
                        Icons.Filled.Mic,
                        description = null,
                        tint = Color.White,
                        size = 32.dp,
                    )
                }
            }

            Spacer(Modifier.height(5.dp))
            ActionPill(
                text = if (listening) strings.cancel else strings.enter,
                onClick = {
                    if (listening) {
                        listening = false
                    } else {
                        onEnterText()
                    }
                },
                modifier = Modifier.width(120.dp),
                containerColor = if (listening) palette.elevated else palette.accent,
                contentColor = if (listening) palette.text else Color.White,
                height = 38.dp,
                fontSize = 12.sp,
                borderColor = if (listening) palette.divider else null,
            )
        }
    }
}
