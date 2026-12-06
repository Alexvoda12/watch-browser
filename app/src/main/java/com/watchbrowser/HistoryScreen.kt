package com.watchbrowser

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private sealed interface HistoryListItem {
    data class Header(val label: String) : HistoryListItem
    data class Entry(val value: HistoryEntity) : HistoryListItem
}

@Composable
fun HistoryScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpen: (HistoryEntity) -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val all by container.history.all.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    var actionsFor by remember { mutableStateOf<HistoryEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<HistoryEntity?>(null) }
    var clearConfirm by remember { mutableStateOf(false) }

    val filtered = remember(all, query) {
        if (query.isBlank()) all
        else all.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.url.contains(query, ignoreCase = true) ||
                it.domain.contains(query, ignoreCase = true)
        }
    }

    val rows = remember(filtered, strings) {
        buildList {
            var lastLabel: String? = null
            filtered.forEach { entry ->
                val label = groupDateLabel(entry.visitedAt, strings)
                if (label != lastLabel) {
                    add(HistoryListItem.Header(label))
                    lastLabel = label
                }
                add(HistoryListItem.Entry(entry))
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(
            title = strings.history,
            onBack = onBack,
            trailing = {
                CircleIconButton(
                    icon = Icons.Filled.Delete,
                    description = strings.clearHistory,
                    onClick = { clearConfirm = true },
                    visualSize = 28.dp,
                    iconSize = 15.dp,
                    containerColor = palette.elevated,
                    contentColor = if (all.isEmpty()) palette.secondary else palette.error,
                    touchSize = 40.dp,
                    disabled = all.isEmpty(),
                )
            },
        )
        Spacer(Modifier.height(5.dp))
        CompactTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = strings.searchHistory,
            modifier = Modifier.width(178.dp).align(Alignment.CenterHorizontally),
            leadingIcon = Icons.Filled.Search,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 35.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WatchText(
                strings.historyCountLabel(all.size),
                size = 8.5.sp,
                color = palette.secondary,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(2.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
                .padding(bottom = 42.dp),
        ) {
            if (rows.isEmpty()) {
                EmptyState(
                    title = if (all.isEmpty()) strings.noHistory else strings.noSearchResults,
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(rows) { row ->
                        when (row) {
                            is HistoryListItem.Header -> WatchText(
                                row.label,
                                modifier = Modifier.fillMaxWidth().padding(start = 5.dp, top = 5.dp, bottom = 2.dp),
                                size = 8.5.sp,
                                color = palette.accent,
                                weight = FontWeight.Bold,
                                maxLines = 1,
                            )

                            is HistoryListItem.Entry -> HistoryEntryRow(
                                entry = row.value,
                                onClick = { onOpen(row.value) },
                                onLongClick = { actionsFor = row.value },
                            )
                        }
                    }
                }
            }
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
                    onClick = { onOpen(action) },
                ),
                MenuItem(
                    label = strings.copyLink,
                    icon = Icons.Filled.ContentCopy,
                    onClick = {
                        clipboard.setText(AnnotatedString(action.url))
                        onToast(strings.linkCopied)
                    },
                ),
                MenuItem(
                    label = strings.deleteEntry,
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { deleteTarget = action },
                ),
            ),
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
                    container.history.delete(toDelete)
                    onToast(strings.entryDeleted)
                }
            },
        )
    }

    if (clearConfirm) {
        ConfirmDialog(
            title = strings.clearHistoryConfirm,
            message = strings.historyCountLabel(all.size),
            confirmText = strings.clear,
            onDismiss = { clearConfirm = false },
            onConfirm = {
                scope.launch {
                    container.history.clear()
                    onToast(strings.historyCleared)
                }
            },
        )
    }
}

@Composable
private fun HistoryEntryRow(
    entry: HistoryEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(49.dp)
            .clip(RoundedCornerShape(13.dp))
            .pointerInput(entry.id) {
                detectTapGestures(onTap = { onClick() }, onLongPress = { onLongClick() })
            }
            .semantics {
                contentDescription = entry.title
                role = Role.Button
                onClick(label = entry.title) {
                    onClick()
                    true
                }
            }
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Favicon(entry.url, entry.favicon, 23.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            WatchText(
                entry.title.ifBlank { entry.domain },
                size = 11.sp,
                weight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            WatchText(
                entry.domain,
                size = 8.5.sp,
                color = palette.secondary,
                maxLines = 1,
            )
        }
        WatchText(
            formatHistoryTime(entry.visitedAt, android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current), strings.lang),
            modifier = Modifier.padding(end = 4.dp),
            size = 8.sp,
            color = palette.secondary,
            maxLines = 1,
        )
    }
}
