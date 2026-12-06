package com.watchbrowser

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close

@Composable
fun WatchText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 13.sp,
    color: Color = LocalPalette.current.text,
    weight: FontWeight = FontWeight.Medium,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    align: TextAlign = TextAlign.Start,
    style: TextStyle? = null,
    lineHeight: TextUnit = (size.value * 1.18f).sp,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = (style ?: TextStyle(
            fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
            fontSize = size,
            lineHeight = lineHeight,
            fontWeight = weight,
            color = color,
            textAlign = align
        )),
        maxLines = maxLines,
        overflow = overflow,
    )
}

@Composable
fun WatchIcon(
    icon: ImageVector,
    description: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalPalette.current.text,
    size: Dp = 20.dp,
) {
    Image(
        painter = rememberVectorPainter(icon),
        contentDescription = description,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    containerColor: Color = LocalPalette.current.elevated,
    contentColor: Color = LocalPalette.current.text,
    disabled: Boolean = false,
    borderColor: Color? = null,
    badge: String? = null,
    badgeColor: Color = LocalPalette.current.accent,
    touchSize: Dp = 44.dp,
) {
    val palette = LocalPalette.current
    Box(
        modifier = modifier
            .size(touchSize)
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(enabled = !disabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .alpha(if (disabled) 0.35f else 1f)
                .clip(CircleShape)
                .background(containerColor)
                .then(if (borderColor != null) Modifier.border(1.dp, borderColor, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            WatchIcon(icon = icon, description = null, tint = contentColor, size = iconSize)
        }
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                WatchText(
                    text = badge.take(2),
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
fun ActionPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = LocalPalette.current.accent,
    contentColor: Color = LocalPalette.current.onAccent,
    disabled: Boolean = false,
    leadingIcon: ImageVector? = null,
    iconSize: Dp = 16.dp,
    height: Dp = 38.dp,
    fontSize: TextUnit = 12.sp,
    borderColor: Color? = null,
) {
    Box(
        modifier = modifier
            .height(height)
            .alpha(if (disabled) 0.4f else 1f)
            .clip(RoundedCornerShape(percent = 50))
            .background(containerColor)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, RoundedCornerShape(percent = 50)) else Modifier)
            .clickable(enabled = !disabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (leadingIcon != null) {
                WatchIcon(leadingIcon, null, tint = contentColor, size = iconSize)
                Spacer(Modifier.width(6.dp))
            }
            WatchText(
                text = text,
                size = fontSize,
                color = contentColor,
                weight = FontWeight.SemiBold,
                maxLines = 1,
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 34.dp, end = 34.dp, top = 26.dp, bottom = 0.dp)
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            CircleIconButton(
                icon = Icons.Filled.ArrowBack,
                description = LocalStrings.current.back,
                onClick = onBack,
                visualSize = 30.dp,
                iconSize = 17.dp,
                containerColor = LocalPalette.current.surface,
            )
        } else {
            Spacer(Modifier.width(44.dp))
        }
        WatchText(
            text = title,
            modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
            size = 16.sp,
            weight = FontWeight.Bold,
            maxLines = 1,
            align = TextAlign.Center,
        )
        if (trailing != null) {
            trailing()
        } else {
            Spacer(Modifier.width(44.dp))
        }
    }
}

@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        ScreenHeader(title = title, onBack = onBack, trailing = trailing)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp),
        ) {
            content()
            Spacer(Modifier.height(34.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun SettingsRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    leading: ImageVector? = null,
    enabled: Boolean = true,
    accent: Color? = null,
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            WatchIcon(leading, null, tint = accent ?: palette.secondary, size = 18.dp)
            Spacer(Modifier.width(9.dp))
        }
        Column(Modifier.weight(1f)) {
            WatchText(title, size = 12.5.sp, weight = FontWeight.Medium, maxLines = 1)
            if (!subtitle.isNullOrBlank()) {
                WatchText(subtitle, size = 9.sp, color = palette.secondary, maxLines = 1)
            }
        }
        if (value != null) {
            Spacer(Modifier.width(5.dp))
            WatchText(
                value,
                size = 10.sp,
                color = accent ?: palette.secondary,
                maxLines = 1,
                align = TextAlign.End,
            )
        }
    }
}

@Composable
fun DividerLine(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalPalette.current.divider)
    )
}

@Composable
fun ModalScrim(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onDismiss)
    val consumeClicks = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalPalette.current.scrim)
            .clickable(role = Role.Button, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clickable(
                    interactionSource = consumeClicks,
                    indication = null,
                    role = Role.Button,
                    onClick = {},
                )
                .widthIn(max = 198.dp)
                .heightIn(max = 218.dp)
                .clip(RoundedCornerShape(LocalPalette.current.radiusLarge.dp))
                .background(LocalPalette.current.surface)
                .border(1.dp, LocalPalette.current.divider, RoundedCornerShape(LocalPalette.current.radiusLarge.dp))
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            content()
        }
    }
}

@Composable
fun ModalMenu(
    title: String,
    onDismiss: () -> Unit,
    items: List<MenuItem>,
    footer: (@Composable () -> Unit)? = null,
) {
    ModalScrim(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 196.dp).verticalScroll(rememberScrollState())) {
            WatchText(
                title,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                size = 12.sp,
                weight = FontWeight.Bold,
                maxLines = 2,
                align = TextAlign.Center,
            )
            items.forEach { item ->
                MenuRow(item = item, onDismiss = onDismiss)
            }
            if (footer != null) footer()
        }
    }
}

data class MenuItem(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
)

@Composable
fun MenuRow(item: MenuItem, onDismiss: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .alpha(if (item.enabled) 1f else 0.35f)
            .clickable(enabled = item.enabled, role = Role.Button) {
                onDismiss()
                item.onClick()
            }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.icon != null) {
            WatchIcon(
                item.icon,
                null,
                tint = if (item.destructive) palette.error else palette.secondary,
                size = 16.dp,
            )
            Spacer(Modifier.width(8.dp))
        }
        WatchText(
            item.label,
            size = 11.5.sp,
            color = if (item.destructive) palette.error else palette.text,
            weight = FontWeight.Medium,
            maxLines = 2,
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String? = null,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    val palette = LocalPalette.current
    val strings = LocalStrings.current
    ModalScrim(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            WatchText(
                title,
                size = 12.5.sp,
                weight = FontWeight.Bold,
                maxLines = 3,
                align = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            if (!message.isNullOrBlank()) {
                Spacer(Modifier.height(5.dp))
                WatchText(
                    message,
                    size = 9.5.sp,
                    color = palette.secondary,
                    maxLines = 4,
                    align = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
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
                    text = confirmText,
                    onClick = { onDismiss(); onConfirm() },
                    modifier = Modifier.weight(1f),
                    containerColor = if (destructive) palette.error else palette.accent,
                    contentColor = Color.White,
                    height = 34.dp,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        WatchText(
            title,
            size = 12.sp,
            color = LocalPalette.current.secondary,
            weight = FontWeight.SemiBold,
            maxLines = 2,
            align = TextAlign.Center,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(5.dp))
            WatchText(
                subtitle,
                size = 9.sp,
                color = LocalPalette.current.secondary.copy(alpha = 0.8f),
                maxLines = 3,
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
fun Favicon(url: String, faviconBase64: String?, size: Dp = 22.dp) {
    val domain = hostOf(url)
    val bitmap: ImageBitmap? = remember(faviconBase64) {
        faviconBase64?.let {
            runCatching {
                val bytes = Base64.decode(it, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val palette = LocalPalette.current
    val hue = remember(domain) {
        kotlin.math.abs(domain.hashCode() % 360).toFloat()
    }
    val bg = androidx.compose.ui.graphics.Color.hsv(hue, 0.55f, 0.55f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(7.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)),
                contentScale = ContentScale.Crop,
            )
        } else {
            WatchText(
                text = domain.firstOrNull()?.uppercase() ?: "?",
                size = (size.value * 0.43f).sp,
                color = Color.White,
                weight = FontWeight.Bold,
                maxLines = 1,
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
fun CheckMark(tint: Color = LocalPalette.current.accent) {
    WatchIcon(Icons.Filled.Check, null, tint = tint, size = 16.dp)
}

@Composable
fun CloseButton(description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    CircleIconButton(
        icon = Icons.Filled.Close,
        description = description,
        onClick = onClick,
        modifier = modifier,
        visualSize = 30.dp,
        iconSize = 16.dp,
        containerColor = LocalPalette.current.elevated,
    )
}
