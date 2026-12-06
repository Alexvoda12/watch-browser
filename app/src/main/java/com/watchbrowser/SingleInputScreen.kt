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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Compact text-entry screen for the watch. The input bar sits in the vertical centre so the
 * round display does not clip the back button or the submit arrow. The Wear OS IME uses
 * full-screen extract mode; that is expected, and the Enter/action key submits here.
 */
@Composable
fun SingleInputScreen(
    title: String,
    initial: String,
    hint: String,
    confirmText: String,
    onBack: () -> Unit,
    onConfirm: (String) -> Unit,
    engineLabel: String? = null,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var value by remember(initial) {
        mutableStateOf(TextFieldValue(initial, androidx.compose.ui.text.TextRange(initial.length)))
    }

    fun submit() {
        val text = value.text.trim()
        if (text.isNotEmpty()) {
            keyboard?.hide()
            onConfirm(text)
        }
    }

    LaunchedEffect(Unit) {
        delay(250)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    val shownHint = when {
        engineLabel != null -> "${strings.searchWithPrefix} $engineLabel"
        else -> hint
    }

    Column(
        modifier = Modifier.background(Color.Black).fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(palette.elevated)
                    .clickable {
                        keyboard?.hide()
                        onBack()
                    },
                contentAlignment = Alignment.Center,
            ) {
                WatchText("←", size = 20.sp, color = palette.text, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.elevated)
                    .padding(start = 14.dp, end = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.text.isEmpty()) {
                    WatchText(
                        shownHint,
                        modifier = Modifier.padding(end = 38.dp),
                        size = 10.5.sp,
                        color = palette.secondary,
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 38.dp)
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                            if (enter && event.type == KeyEventType.KeyDown) {
                                submit()
                                true
                            } else {
                                false
                            }
                        },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = palette.text,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = { submit() },
                        onSearch = { submit() },
                        onDone = { submit() },
                    ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (value.text.isBlank()) palette.elevated else palette.accent)
                        .clickable(enabled = value.text.isNotBlank()) { submit() },
                    contentAlignment = Alignment.Center,
                ) {
                    WatchText(
                        "→",
                        size = 17.sp,
                        weight = FontWeight.Bold,
                        color = if (value.text.isBlank()) palette.secondary else Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
