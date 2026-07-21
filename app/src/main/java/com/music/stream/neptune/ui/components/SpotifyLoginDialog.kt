package com.music.stream.neptune.ui.components

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.spotify.SpotifyAuth
import com.music.stream.neptune.data.spotify.SpotifyAuthManager

@Composable
fun SpotifyLoginDialog(
    authManager: SpotifyAuthManager,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.userAgentString =
                                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val cookies = CookieManager.getInstance().getCookie(url)
                                    if (cookies != null && cookies.contains("sp_dc=")) {
                                        val spDc = cookies.split(";")
                                            .find { it.trim().startsWith("sp_dc=") }
                                            ?.substringAfter("sp_dc=")
                                            ?.trim()

                                        if (!spDc.isNullOrEmpty()) {
                                            authManager.saveSpDcCookie(spDc)
                                            onSuccess()
                                            onDismiss()
                                        }
                                    }
                                }
                            }
                            loadUrl(SpotifyAuth.LOGIN_URL)
                        }
                    }
                )
            }
        }
    }
}
