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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PasswordsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val passwords by container.passwords.entries.collectAsState()
    var actionsFor by remember { mutableStateOf<SavedPassword?>(null) }
    var deleteTarget by remember { mutableStateOf<SavedPassword?>(null) }
    var clearConfirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(
            title = strings.passwords,
            onBack = onBack,
            trailing = {
                CircleIconButton(
                    icon = Icons.Filled.Delete,
                    description = strings.clearPasswords,
                    onClick = { clearConfirm = true },
                    visualSize = 28.dp,
                    iconSize = 15.dp,
                    containerColor = palette.elevated,
                    contentColor = if (passwords.isEmpty()) palette.secondary else palette.error,
                    touchSize = 40.dp,
                    disabled = passwords.isEmpty(),
                )
            },
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 30.dp)
                .padding(bottom = 42.dp),
        ) {
            if (passwords.isEmpty()) {
                EmptyState(strings.noPasswords, strings.noPasswordsHint)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(passwords, key = { it.id }) { entry ->
                        PasswordRow(entry = entry, onClick = { actionsFor = entry })
                    }
                }
            }
        }
    }

    val action = actionsFor
    if (action != null) {
        ModalMenu(
            title = action.host,
            onDismiss = { actionsFor = null },
            items = listOf(
                MenuItem(
                    label = strings.delete,
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { deleteTarget = action },
                ),
            ),
            footer = {
                WatchText(
                    action.username.ifBlank { strings.username },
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
            title = strings.deletePassword,
            message = toDelete.host,
            confirmText = strings.delete,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                if (container.passwords.remove(toDelete.id)) {
                    onToast(strings.passwordRemoved)
                } else {
                    onToast(strings.passwordSaveFailed)
                }
            },
        )
    }

    if (clearConfirm) {
        ConfirmDialog(
            title = strings.clearPasswordsConfirm,
            confirmText = strings.clear,
            onDismiss = { clearConfirm = false },
            onConfirm = {
                if (container.passwords.clear()) onToast(strings.passwordsCleared)
                else onToast(strings.passwordSaveFailed)
            },
        )
    }
}

@Composable
private fun PasswordRow(entry: SavedPassword, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = entry.host
                role = Role.Button
            }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WatchIcon(Icons.Filled.Lock, null, tint = palette.accent, size = 18.dp)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            WatchText(
                entry.host,
                size = 11.5.sp,
                weight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            WatchText(
                entry.username.ifBlank { "—" },
                size = 8.5.sp,
                color = palette.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
