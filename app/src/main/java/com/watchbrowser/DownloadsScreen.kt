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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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

@Composable
fun DownloadsScreen(
    activity: BrowserActivity,
    container: AppContainer,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val records by container.downloads.records.collectAsState()
    var actionsFor by remember { mutableStateOf<DownloadEntity?>(null) }
    var removeTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var clearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(container) {
        while (true) {
            container.downloads.refresh()
            delay(1000)
        }
    }

    val completed = records.count { it.status == DownloadStatus.DONE.name }
    val active = records.count {
        it.status == DownloadStatus.PENDING.name ||
            it.status == DownloadStatus.RUNNING.name ||
            it.status == DownloadStatus.PAUSED.name
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(
            title = strings.downloads,
            onBack = onBack,
            trailing = {
                CircleIconButton(
                    icon = Icons.Filled.Delete,
                    description = strings.clearCompleted,
                    onClick = { clearConfirm = true },
                    visualSize = 28.dp,
                    iconSize = 15.dp,
                    containerColor = palette.elevated,
                    contentColor = if (completed == 0) palette.secondary else palette.error,
                    touchSize = 40.dp,
                    disabled = completed == 0,
                )
            },
        )
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 35.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            WatchText(
                strings.downloadCountLabel(records.size),
                size = 8.5.sp,
                color = palette.secondary,
                maxLines = 1,
            )
            if (active > 0) {
                WatchText(
                    "${strings.downloading}: $active/2",
                    size = 8.5.sp,
                    color = palette.accent,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(5.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
                .padding(bottom = 42.dp),
        ) {
            if (records.isEmpty()) {
                EmptyState(strings.noDownloads)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(records, key = { it.id }) { record ->
                        DownloadRow(
                            record = record,
                            onOpen = {
                                if (container.downloads.open(activity, record)) Unit
                                else onToast(strings.cannotOpenFile)
                            },
                            onLongClick = { actionsFor = record },
                        )
                    }
                }
            }
        }
    }

    val action = actionsFor
    if (action != null) {
        val done = action.status == DownloadStatus.DONE.name
        ModalMenu(
            title = action.fileName,
            onDismiss = { actionsFor = null },
            items = buildList {
                if (done) {
                    add(MenuItem(
                        label = strings.openFile,
                        icon = Icons.Filled.OpenInNew,
                        onClick = {
                            if (!container.downloads.open(activity, action)) {
                                onToast(strings.cannotOpenFile)
                            }
                        },
                    ))
                    add(MenuItem(
                        label = strings.share,
                        icon = Icons.Filled.Share,
                        onClick = {
                            if (!container.downloads.share(activity, action)) {
                                onToast(strings.noAppForFile)
                            }
                        },
                    ))
                }
                add(MenuItem(
                    label = strings.removeDownload,
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { removeTarget = action },
                ))
            },
            footer = {
                WatchText(
                    statusText(action, strings),
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
                    size = 8.5.sp,
                    color = palette.secondary,
                    maxLines = 1,
                    align = TextAlign.Center,
                )
            },
        )
    }

    val toRemove = removeTarget
    if (toRemove != null) {
        ConfirmDialog(
            title = strings.removeDownload,
            message = toRemove.fileName,
            confirmText = strings.remove,
            onDismiss = { removeTarget = null },
            onConfirm = {
                container.downloads.remove(toRemove)
                onToast(strings.downloadRemoved)
            },
        )
    }

    if (clearConfirm) {
        ConfirmDialog(
            title = strings.clearCompleted,
            message = strings.downloadCountLabel(completed),
            confirmText = strings.clear,
            onDismiss = { clearConfirm = false },
            onConfirm = {
                container.downloads.clearCompleted()
                onToast(strings.downloadRemoved)
            },
        )
    }
}

@Composable
private fun DownloadRow(
    record: DownloadEntity,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val done = record.status == DownloadStatus.DONE.name
    val statusColor = when (record.status) {
        DownloadStatus.DONE.name -> palette.success
        DownloadStatus.ERROR.name, DownloadStatus.CANCELLED.name -> palette.error
        DownloadStatus.RUNNING.name, DownloadStatus.PENDING.name -> palette.accent
        else -> palette.secondary
    }
    val progress = if (record.totalBytes > 0) {
        (record.downloadedBytes.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val showProgress = record.status == DownloadStatus.RUNNING.name ||
        record.status == DownloadStatus.PENDING.name

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (showProgress) 62.dp else 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(record.id) {
                detectTapGestures(
                    onTap = { if (done) onOpen() else onLongClick() },
                    onLongPress = { onLongClick() },
                )
            }
            .semantics {
                contentDescription = record.fileName
                role = Role.Button
                onClick(label = record.fileName) {
                    if (done) onOpen() else onLongClick()
                    true
                }
            }
            .padding(horizontal = 5.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(palette.elevated),
            contentAlignment = Alignment.Center,
        ) {
            WatchIcon(
                Icons.Filled.Download,
                null,
                tint = if (done) palette.success else palette.accent,
                size = 16.dp,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            WatchText(
                record.fileName,
                size = 10.5.sp,
                weight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                WatchText(
                    statusText(record, strings),
                    size = 8.5.sp,
                    color = statusColor,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                WatchText(
                    sizeText(record, strings),
                    size = 8.sp,
                    color = palette.secondary,
                    maxLines = 1,
                )
            }
            if (showProgress) {
                Spacer(Modifier.height(3.dp))
                ThinProgress(progress)
            }
        }
    }
}

private fun statusText(record: DownloadEntity, strings: Strings): String {
    return when (record.status) {
        DownloadStatus.PENDING.name -> strings.downloading
        DownloadStatus.RUNNING.name -> {
            if (record.totalBytes > 0) {
                val pct = (record.downloadedBytes * 100 / record.totalBytes).coerceIn(0, 100)
                "${strings.downloading} · $pct%"
            } else strings.downloading
        }
        DownloadStatus.PAUSED.name -> strings.paused
        DownloadStatus.DONE.name -> strings.completed
        DownloadStatus.ERROR.name -> strings.error
        DownloadStatus.CANCELLED.name -> strings.cancelled
        else -> strings.downloading
    }
}

private fun sizeText(record: DownloadEntity, strings: Strings): String {
    return when {
        record.totalBytes > 0 -> "${formatBytes(record.downloadedBytes)} / ${formatBytes(record.totalBytes)}"
        record.downloadedBytes > 0 -> formatBytes(record.downloadedBytes)
        else -> strings.unknownSize
    }
}
