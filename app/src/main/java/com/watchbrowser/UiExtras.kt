package com.watchbrowser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatBytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
    if (bytes < 0) return "—"
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (value >= 10 || value == value.toLong().toDouble()) {
        String.format(locale, "%.0f %s", value, units[index])
    } else {
        String.format(locale, "%.1f %s", value, units[index])
    }
}

fun stringsLocale(lang: AppLang): Locale = if (lang == AppLang.RU) Locale("ru", "RU") else Locale.ENGLISH

fun formatClock(timestamp: Long, is24Hour: Boolean, lang: AppLang): String {
    val locale = stringsLocale(lang)
    val pattern = if (is24Hour) "HH:mm" else "h:mm"
    return DateTimeFormatter.ofPattern(pattern, locale)
        .format(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()))
}

fun formatHistoryTime(timestamp: Long, is24Hour: Boolean, lang: AppLang): String =
    formatClock(timestamp, is24Hour, lang)

fun groupDateLabel(timestamp: Long, strings: Strings, nowMillis: Long = System.currentTimeMillis()): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val yesterday = today.minusDays(1)
    return when (date) {
        today -> strings.today
        yesterday -> strings.yesterday
        else -> DateTimeFormatter.ofPattern(
            if (date.year == today.year) "d MMMM" else "d MMMM yyyy",
            stringsLocale(strings.lang)
        ).format(date)
    }
}

fun formatShortDate(timestamp: Long, strings: Strings): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
    return DateTimeFormatter.ofPattern("d MMMM yyyy", stringsLocale(strings.lang)).format(date)
}

@Composable
fun CompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    imeAction: ImeAction = ImeAction.Search,
    onImeAction: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    enabled: Boolean = true,
) {
    val palette = LocalPalette.current
    val focusModifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.elevated)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            WatchIcon(leadingIcon, null, tint = palette.secondary, size = 15.dp)
            Spacer(Modifier.width(6.dp))
        }
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                WatchText(
                    placeholder,
                    size = 10.5.sp,
                    color = palette.secondary,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().focusRequesterOrNoop(focusRequester),
                enabled = enabled,
                singleLine = true,
                textStyle = BodyStyle.copy(
                    color = palette.text,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardType,
                    imeAction = imeAction,
                ),
                keyboardActions = KeyboardActions(
                    onSearch = { onImeAction?.invoke() },
                    onGo = { onImeAction?.invoke() },
                    onDone = { onImeAction?.invoke() },
                ),
            )
        }
    }
}

private fun Modifier.focusRequesterOrNoop(focusRequester: FocusRequester?): Modifier =
    if (focusRequester != null) this.focusRequester(focusRequester) else this

@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val palette = LocalPalette.current
    Column(modifier.fillMaxWidth()) {
        WatchText(label, size = 9.sp, color = palette.secondary, weight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.elevated)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                WatchText(placeholder, size = 11.sp, color = palette.secondary, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().focusRequesterOrNoop(focusRequester),
                singleLine = true,
                textStyle = BodyStyle.copy(
                    color = palette.text,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                ),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                keyboardActions = KeyboardActions(
                    onNext = { onImeAction?.invoke() },
                    onSearch = { onImeAction?.invoke() },
                    onGo = { onImeAction?.invoke() },
                    onDone = { onImeAction?.invoke() },
                ),
            )
        }
    }
}

@Composable
fun ToggleTrack(checked: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Box(
        modifier = modifier
            .size(width = 34.dp, height = 20.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) palette.accent else palette.divider),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(if (checked) Color.White else palette.secondary)
        )
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: ImageVector? = null,
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(role = Role.Switch, onClick = onToggle)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            WatchIcon(leading, null, tint = palette.secondary, size = 18.dp)
            Spacer(Modifier.width(9.dp))
        }
        Column(Modifier.weight(1f)) {
            WatchText(title, size = 12.5.sp, weight = FontWeight.Medium, maxLines = 1)
            if (subtitle != null) {
                WatchText(subtitle, size = 9.sp, color = palette.secondary, maxLines = 1)
            }
        }
        ToggleTrack(checked = checked)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    WatchText(
        text = text,
        modifier = modifier.fillMaxWidth().padding(start = 6.dp, top = 9.dp, bottom = 2.dp),
        size = 9.sp,
        color = palette.accent,
        weight = FontWeight.Bold,
        maxLines = 1,
    )
}

@Composable
fun CheckRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (checked) palette.accent else palette.elevated)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (checked) CheckMark(tint = Color.White)
        }
        Spacer(Modifier.width(10.dp))
        WatchText(label, size = 11.5.sp, maxLines = 2)
    }
}

@Composable
fun ThinProgress(fraction: Float, modifier: Modifier = Modifier, color: Color = LocalPalette.current.accent) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(LocalPalette.current.divider)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(3.dp)
                .background(color)
        )
    }
}

@Composable
fun CompactHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 34.dp, end = 34.dp, top = 22.dp)
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            CircleIconButton(
                icon = Icons.Filled.ArrowBack,
                description = LocalStrings.current.back,
                onClick = onBack,
                visualSize = 28.dp,
                iconSize = 16.dp,
                containerColor = palette.elevated,
                touchSize = 40.dp,
            )
        } else {
            Spacer(Modifier.width(40.dp))
        }
        WatchText(
            title,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            size = if (title.length > 11) 13.sp else 15.sp,
            weight = FontWeight.Bold,
            maxLines = 1,
            align = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (trailing != null) trailing() else Spacer(Modifier.width(24.dp))
    }
}
