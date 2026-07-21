package com.music.stream.neptune.ui.screens

import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SpotifyLoginScreen(onLoginSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var isExchangingToken by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(AppBackground.toArgb()))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    // Clear old cookies to ensure fresh login
                    CookieManager.getInstance().removeAllCookies(null)
                    
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false
                            
                            // Check for sp_dc cookie after each page load
                            val cookies = CookieManager.getInstance().getCookie("https://open.spotify.com")
                            if (cookies != null) {
                                val spDc = cookies.split("; ")
                                    .find { it.startsWith("sp_dc=") }
                                    ?.substringAfter("sp_dc=")
                                val spKey = cookies.split("; ")
                                    .find { it.startsWith("sp_key=") }
                                    ?.substringAfter("sp_key=")
                                    .orEmpty()
                                    
                                if (!spDc.isNullOrBlank() && spDc.length > 10) {
                                    isExchangingToken = true
                                    scope.launch {
                                        SpotifySession.save(ctx, spDc, spKey)
                                        val token = SpotifyTokenProvider.ensureToken(ctx)
                                        if (token != null) {
                                            onLoginSuccess()
                                        } else {
                                            isExchangingToken = false
                                        }
                                    }
                                }
                            }
                        }
                    }
                    loadUrl(SpotifyAuth.LOGIN_URL)
                }
            }
        )
        
        if (isLoading || isExchangingToken) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(AppBackground.toArgb()).copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFF1DB954))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (isExchangingToken) "Logging in..." else "Loading Spotify...",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
