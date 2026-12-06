package com.watchbrowser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun BookmarkEditScreen(
    container: AppContainer,
    bookmark: BookmarkEntity?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    var title by remember(bookmark?.id) { mutableStateOf(bookmark?.title.orEmpty()) }
    var url by remember(bookmark?.id) { mutableStateOf(bookmark?.url.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    val urlFocus = remember { FocusRequester() }

    fun save() {
        if (saving) return
        val raw = url.trim()
        val resolved = UrlTarget.resolve(raw, SearchEngine.GOOGLE)
        val target = resolved.url
        if (target == null || !isHttpUrl(target)) {
            onToast(strings.invalidUrl)
            return
        }
        saving = true
        scope.launch {
            val ok = if (bookmark == null) {
                container.bookmarks.addManual(target, title.trim())
            } else {
                container.bookmarks.update(bookmark, title.trim(), target)
            }
            saving = false
            if (ok) onSaved() else onToast(strings.duplicateBookmark)
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(
            title = if (bookmark == null) strings.addBookmark else strings.editBookmark,
            onBack = onBack,
        )
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompactTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = strings.title,
                modifier = Modifier.fillMaxWidth(),
                imeAction = ImeAction.Next,
                onImeAction = { runCatching { urlFocus.requestFocus() } },
            )
            CompactTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = strings.url,
                modifier = Modifier.fillMaxWidth(),
                focusRequester = urlFocus,
                imeAction = ImeAction.Done,
                onImeAction = { save() },
                keyboardType = KeyboardType.Uri,
            )
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActionPill(
                    text = strings.cancel,
                    onClick = onBack,
                    modifier = Modifier.weight(1f),
                    containerColor = palette.elevated,
                    contentColor = palette.text,
                    height = 36.dp,
                    fontSize = 11.sp,
                )
                ActionPill(
                    text = strings.save,
                    onClick = { save() },
                    modifier = Modifier.weight(1f),
                    containerColor = palette.accent,
                    contentColor = Color.White,
                    height = 36.dp,
                    fontSize = 11.sp,
                    disabled = saving,
                )
            }
            WatchText(
                "https://example.com",
                size = 8.sp,
                color = palette.secondary,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
