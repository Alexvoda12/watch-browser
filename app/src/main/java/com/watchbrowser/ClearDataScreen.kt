package com.watchbrowser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ClearDataScreen(
    activity: BrowserActivity,
    container: AppContainer,
    controller: BrowserController,
    isPrivate: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    var selection by remember { mutableStateOf(ClearSelection()) }
    var confirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(title = strings.clearData, onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp),
        ) {
            WatchText(
                strings.bookmarksNotDeleted,
                size = 9.sp,
                color = palette.secondary,
                maxLines = 2,
            )
            Spacer(Modifier.height(4.dp))
            CheckRow(
                label = strings.cookiesAndSiteData,
                checked = selection.cookies,
                onToggle = { selection = selection.copy(cookies = !selection.cookies) },
            )
            CheckRow(
                label = strings.cache,
                checked = selection.cache,
                onToggle = { selection = selection.copy(cache = !selection.cache) },
            )
            if (!isPrivate) {
                CheckRow(
                    label = strings.history,
                    checked = selection.history,
                    onToggle = { selection = selection.copy(history = !selection.history) },
                )
            }
            CheckRow(
                label = strings.sitePermissions,
                checked = selection.permissions,
                onToggle = { selection = selection.copy(permissions = !selection.permissions) },
            )
            if (!isPrivate) {
                CheckRow(
                    label = strings.downloadsList,
                    checked = selection.downloads,
                    onToggle = { selection = selection.copy(downloads = !selection.downloads) },
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ActionPill(
                text = strings.clear,
                onClick = {
                    if (!selection.any) onToast(strings.selectAtLeastOne) else confirm = true
                },
                modifier = Modifier.width(146.dp),
                containerColor = if (selection.any) palette.error else palette.elevated,
                contentColor = if (selection.any) Color.White else palette.secondary,
                height = 36.dp,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(25.dp))
    }

    if (confirm) {
        val summary = buildList {
            if (selection.cookies) add(strings.cookiesAndSiteData)
            if (selection.cache) add(strings.cache)
            if (!isPrivate && selection.history) add(strings.history)
            if (selection.permissions) add(strings.sitePermissions)
            if (!isPrivate && selection.downloads) add(strings.downloadsList)
        }.joinToString(", ")
        ConfirmDialog(
            title = strings.clearDataConfirm,
            message = summary,
            confirmText = strings.clear,
            onDismiss = { confirm = false },
            onConfirm = {
                if (selection.cookies) WebDataCleaner.clearCookiesAndSiteData(activity, controller)
                if (selection.cache) WebDataCleaner.clearCache(controller)
                if (selection.permissions) WebDataCleaner.clearPermissions(container)
                scope.launch {
                    withContext(Dispatchers.IO) {
                        if (!isPrivate && selection.history) runCatching { container.history.clear() }
                    }
                    if (!isPrivate && selection.downloads) {
                        container.downloads.clearAllRecords()
                        runCatching { withContext(Dispatchers.IO) { container.downloadDao.clear() } }
                    }
                    onDone()
                }
            },
        )
    }
}
