package com.nuvio.tv.retrobox

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.tv.material3.Text
import com.nuvio.tv.mobile.mobileTap
import com.nuvio.tv.ui.theme.NuvioTheme

/**
 * RetroBox full screen: like real TV. Up and Down (or CH+ and CH-) change channel, the numbers go straight
 * to one, OK shows what's on, Menu, Left or Back go back to the guide ([onBack]).
 */
@Composable
fun RetroBoxPlayerScreen(onBack: () -> Unit) {
    val s = RetroBoxSession
    s.init(LocalContext.current)
    val now = rememberRetroNow()
    val focus = remember { FocusRequester() }
    fun back() = onBack()
    LaunchedEffect(Unit) {
        s.start()
        s.showBanner()
        runCatching { focus.requestFocus() }
    }
    DisposableEffect(Unit) {
        s.enter()
        onDispose { s.leave() }
    }
    BackHandler { back() }
    Box(
        Modifier.fillMaxSize().background(NuvioTheme.colors.Background)
            .focusRequester(focus)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = e.key.nativeKeyCode
                when {
                    e.key == Key.DirectionUp || e.key == Key.ChannelUp -> s.flip(1)
                    e.key == Key.DirectionDown || e.key == Key.ChannelDown -> s.flip(-1)
                    e.key == Key.DirectionLeft || e.key == Key.Menu || e.key == Key.Guide -> back()
                    e.key == Key.DirectionRight || e.key == Key.DirectionCenter || e.key == Key.Enter ||
                        e.key == Key.Info || e.key == Key.NumPadEnter -> s.showBanner()
                    code in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 ->
                        s.digit(code - android.view.KeyEvent.KEYCODE_0)
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .focusable()
            .mobileTap(onClick = { s.showBanner() }, onLongPress = { back() })
    ) {
        RetroVideo(Modifier.fillMaxSize())
        RetroVideoOverlay(compact = false)
        if (s.numberEntry.isNotEmpty()) {
            Text(s.numberEntry, style = NuvioTheme.textStyles.display, color = NuvioTheme.colors.TextPrimary,
                modifier = Modifier.align(Alignment.TopEnd).padding(NuvioTheme.spacing.xxl))
        }
        if (now < s.bannerUntil) RetroBanner(Modifier.align(Alignment.BottomCenter))
    }
}
