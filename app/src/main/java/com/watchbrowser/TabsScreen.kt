package com.watchbrowser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TabsScreen(
    controller: BrowserController,
    isPrivate: Boolean,
    onBack: () -> Unit,
    onNewTab: () -> Unit,
    onSelect: (String) -> Unit,
    onClose: (BrowserTab) -> Unit,
    onPrivateMode: () -> Unit,
    onExitPrivate: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val limit = if (isPrivate) 3 else 5
    val tabs = controller.tabs

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(
            title = if (isPrivate) strings.privateMode else strings.tabs,
            onBack = onBack,
            trailing = {
                WatchText(
                    "${tabs.size}/$limit",
                    modifier = Modifier.width(40.dp),
                    size = 9.sp,
                    color = if (isPrivate) palette.privateColor else palette.secondary,
                    weight = FontWeight.SemiBold,
                    maxLines = 1,
                    align = TextAlign.End,
                )
            },
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 26.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            items(tabs, key = { it.id }) { tab ->
                TabRow(
                    tab = tab,
                    active = tab.id == controller.activeId,
                    isPrivate = isPrivate,
                    onSelect = { onSelect(tab.id) },
                    onClose = { onClose(tab) },
                )
            }
        }

        Row(
            modifier = Modifier
                .padding(bottom = 26.dp)
                .width(156.dp)
                .height(48.dp)
                .align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabBottomAction(
                label = strings.newTab,
                icon = Icons.Filled.Add,
                tint = palette.accent,
                container = palette.accent.copy(alpha = 0.16f),
                enabled = tabs.size < limit,
                onClick = onNewTab,
            )
            if (isPrivate) {
                TabBottomAction(
                    label = strings.exitShort,
                    icon = Icons.Filled.Close,
                    tint = palette.error,
                    container = palette.error.copy(alpha = 0.16f),
                    onClick = onExitPrivate,
                )
            } else {
                TabBottomAction(
                    label = strings.private,
                    icon = Icons.Filled.VisibilityOff,
                    tint = palette.privateColor,
                    container = palette.privateColor.copy(alpha = 0.16f),
                    onClick = onPrivateMode,
                )
            }
        }
    }
}

@Composable
private fun TabRow(
    tab: BrowserTab,
    active: Boolean,
    isPrivate: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(45.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) palette.elevated else Color.Transparent)
            .clickable(role = Role.Button, onClick = onSelect)
            .padding(start = 7.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (active) {
            Box(
                Modifier
                    .size(width = 2.dp, height = 22.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (isPrivate) palette.privateColor else palette.accent)
            )
            Spacer(Modifier.width(5.dp))
        } else {
            Spacer(Modifier.width(7.dp))
        }
        Favicon(tab.url ?: "", tab.favicon, 22.dp)
        Spacer(Modifier.width(7.dp))
        Column(Modifier.weight(1f)) {
            WatchText(
                text = when {
                    tab.showStart -> strings.startScreen
                    tab.title.isNotBlank() -> tab.title
                    tab.url != null -> hostOf(tab.url)
                    else -> strings.newTab
                },
                size = 11.sp,
                weight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            WatchText(
                text = if (tab.showStart || tab.url == null) {
                    if (isPrivate) strings.privateModeSubtitle else strings.newTab
                } else {
                    hostOf(tab.url)
                },
                size = 8.sp,
                color = if (active && isPrivate) palette.privateColor else palette.secondary,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            WatchIcon(Icons.Filled.Close, strings.closeTab, tint = palette.secondary, size = 14.dp)
        }
    }
}

@Composable
private fun TabBottomAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    container: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Column(
        modifier = Modifier
            .width(72.dp)
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(CircleShape).background(container),
            contentAlignment = Alignment.Center,
        ) {
            WatchIcon(icon, label, tint = tint, size = 15.dp)
        }
        Spacer(Modifier.height(1.dp))
        WatchText(
            label,
            size = 8.sp,
            color = LocalPalette.current.secondary,
            weight = FontWeight.Medium,
            maxLines = 1,
            align = TextAlign.Center,
        )
    }
}
