package com.music.stream.neptune.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.metrolist.spotify.SpotifyAuth
import com.music.stream.neptune.data.api.SpotifySession
import com.music.stream.neptune.data.api.SpotifyTokenProvider
import com.music.stream.neptune.ui.theme.AppBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private fun extractCookie(name: String): Pair<String, String>? {
    val domains = listOf("https://open.spotify.com", "https://accounts.spotify.com", "https://spotify.com")
    val cookieManager = CookieManager.getInstance()
    for (domain in domains) {
        val cookies = cookieManager.getCookie(domain) ?: continue
        val match = cookies.split(";")
            .mapNotNull {
                val parts = it.trim().split("=", limit = 2)
                if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
            }
            .firstOrNull { it.first == name && it.second.isNotBlank() }
        if (match != null) {
            val spKey = cookies.split(";")
                .mapNotNull {
                    val parts = it.trim().split("=", limit = 2)
                    if (parts.size == 2) parts[0].trim() to parts[1].trim() else null
                }
                .firstOrNull { it.first == "sp_key" && it.second.isNotBlank() }
                ?.second.orEmpty()
            return match.second to spKey
        }
    }
    return null
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpotifyLoginScreen(onLoginSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Loading Spotify Login...") }
    val loginSuccessTriggered = remember { AtomicBoolean(false) }

    // Poll for sp_dc cookie continuously in the background
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            if (loginSuccessTriggered.get()) continue
            val cookiePair = extractCookie("sp_dc")
            if (cookiePair != null && cookiePair.first.length > 10) {
                if (loginSuccessTriggered.compareAndSet(false, true)) {
                    isProcessing = true
                    statusMessage = "Connecting to Spotify..."
                    val spDc = cookiePair.first
                    val spKey = cookiePair.second
                    SpotifySession.save(context, spDc, spKey)

                    scope.launch(Dispatchers.IO) {
                        var token: String? = null
                        repeat(3) { attempt ->
                            token = SpotifyTokenProvider.ensureToken(context)
                            if (token != null) return@repeat
                            delay(1000)
                        }

                        withContext(Dispatchers.Main) {
                            if (token != null) {
                                statusMessage = "Success!"
                                delay(300)
                                onLoginSuccess()
                            } else {
                                isProcessing = false
                                statusMessage = "Failed to exchange token. Try logging in again."
                                loginSuccessTriggered.set(false)
                            }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(AppBackground.toArgb()))
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            factory = { ctx ->
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)

                WebView(ctx).apply {
                    cookieManager.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.javaScriptCanOpenWindowsAutomatically = true

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            cookieManager.flush()
                        }
                    }

                    loadUrl(SpotifyAuth.LOGIN_URL)
                }
            }
        )

        if (isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(AppBackground.toArgb()).copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFF1DB954))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = statusMessage,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
