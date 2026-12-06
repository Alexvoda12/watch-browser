package com.watchbrowser

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AboutScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    val palette = LocalPalette.current
    val webViewVersion = runCatching {
        "GeckoView ${org.mozilla.geckoview.BuildConfig.MOZ_APP_VERSION}"
    }.getOrNull().orEmpty().ifBlank { "GeckoView" }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        CompactHeader(title = strings.about, onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp),
        ) {
            Spacer(Modifier.height(5.dp))
            WatchText(
                strings.appName,
                modifier = Modifier.fillMaxWidth(),
                size = 17.sp,
                color = palette.accent,
                weight = FontWeight.Bold,
                maxLines = 1,
                align = TextAlign.Center,
            )
            WatchText(
                "v${BuildConfig.VERSION_NAME}",
                modifier = Modifier.fillMaxWidth(),
                size = 9.sp,
                color = palette.secondary,
                maxLines = 1,
                align = TextAlign.Center,
            )
            WatchText(
                "made by DeepDev",
                modifier = Modifier.fillMaxWidth(),
                size = 9.sp,
                color = palette.secondary,
                maxLines = 1,
                align = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            AboutRow(strings.aboutVersion, "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            DividerLine()
            AboutRow(strings.aboutWebView, webViewVersion)
            DividerLine()
            AboutRow(strings.aboutWearOs, Build.VERSION.RELEASE)
            DividerLine()
            AboutRow(strings.aboutModel, Build.MODEL)
            Spacer(Modifier.height(10.dp))
            WatchText(
                strings.aboutLicenses,
                size = 10.sp,
                color = palette.text,
                weight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            WatchText(
                strings.licensesText,
                size = 9.sp,
                color = palette.secondary,
                maxLines = 10,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WatchText(
            label,
            modifier = Modifier.weight(1f),
            size = 10.5.sp,
            color = palette.text,
            maxLines = 1,
        )
        WatchText(
            value,
            modifier = Modifier.padding(start = 8.dp),
            size = 9.5.sp,
            color = palette.secondary,
            maxLines = 1,
            align = TextAlign.End,
        )
    }
}
