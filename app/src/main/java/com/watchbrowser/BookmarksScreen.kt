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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun BookmarksScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpen: (BookmarkEntity) -> Unit,
    onOpenInNewTab: (BookmarkEntity) -> Unit,
    onEdit: (BookmarkEntity) -> Unit,
    onAdd: () -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val bookmarks by container.bookmarks.all.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    var actionsFor by remember { mutableStateOf<BookmarkEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<BookmarkEntity?>(null) }

    val filtered = remember(bookmarks, query) {
        if (query.isBlank()) bookmarks
        else bookmarks.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.url.contains(query, ignoreCase = true) ||
                hostOf(it.url).contains(query, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(
            title = strings.bookmarks,
            onBack = onBack,
            trailing = {
                CircleIconButton(
                    icon = Icons.Filled.Add,
                    description = strings.addBookmarkManually,
                    onClick = onAdd,
                    visualSize = 28.dp,
                    iconSize = 16.dp,
                    containerColor = palette.accent,
                    contentColor = Color.White,
                    touchSize = 40.dp,
                )
            },
        )
        Spacer(Modifier.height(5.dp))
        CompactTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = strings.searchBookmarks,
            modifier = Modifier.width(178.dp).align(Alignment.CenterHorizontally),
            leadingIcon = Icons.Filled.Search,
            imeAction = androidx.compose.ui.text.input.ImeAction.Search,
        )
        Spacer(Modifier.height(5.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
                .padding(bottom = 42.dp),
        ) {
            if (filtered.isEmpty()) {
                EmptyState(
                    title = if (bookmarks.isEmpty()) strings.noSavedBookmarks else strings.noSearchResults,
                    subtitle = if (bookmarks.isEmpty()) strings.bookmarkAddedHint else null,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(filtered, key = { it.id }) { bookmark ->
                        BookmarkManagerRow(
                            bookmark = bookmark,
                            onClick = { onOpen(bookmark) },
                            onLongClick = { actionsFor = bookmark },
                        )
                    }
                }
            }
        }
    }

    val action = actionsFor
    if (action != null) {
        val index = bookmarks.indexOfFirst { it.id == action.id }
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
                    label = strings.openInNewTab,
                    icon = Icons.Filled.OpenInNew,
                    onClick = { onOpenInNewTab(action) },
                ),
                MenuItem(
                    label = strings.edit,
                    icon = Icons.Filled.Edit,
                    onClick = { onEdit(action) },
                ),
                MenuItem(
                    label = strings.moveUp,
                    icon = Icons.Filled.ArrowUpward,
                    enabled = index > 0,
                    onClick = { scope.launch { container.bookmarks.move(action, true) } },
                ),
                MenuItem(
                    label = strings.moveDown,
                    icon = Icons.Filled.ArrowDownward,
                    enabled = index >= 0 && index < bookmarks.lastIndex,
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
                    align = androidx.compose.ui.text.style.TextAlign.Center,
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
private fun BookmarkManagerRow(
    bookmark: BookmarkEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(13.dp))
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
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Favicon(bookmark.url, bookmark.favicon, 24.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            WatchText(
                bookmark.title.ifBlank { hostOf(bookmark.url) },
                size = 11.5.sp,
                weight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            WatchText(
                hostOf(bookmark.url),
                size = 8.5.sp,
                color = palette.secondary,
                maxLines = 1,
            )
        }
    }
}
