package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val GOOGLE_YT_MUSIC_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&uilel=3&passive=true&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26app%3Ddesktop%26hl%3Den%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F"

data class CapturedYouTubeAuth(
    val cookie: String,
    val visitorData: String?,
    val dataSyncId: String?,
    val authUser: String?
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleLoginWebViewDialog(
    onDismiss: () -> Unit,
    onAuthCaptured: (CapturedYouTubeAuth) -> Unit
) {
    var progress by remember { mutableIntStateOf(0) }
    var currentHost by remember { mutableStateOf("accounts.google.com") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hasCompleted by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = SurfaceVoid,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .testTag("google_login_webview_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = SurfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("google_login_close")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close sign in",
                                tint = TextPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MetroEmerald
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sign in with Google",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentHost,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.reload() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Reload page",
                                tint = TextPrimary
                            )
                        }
                    }
                }

                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        color = MetroEmerald,
                        trackColor = SurfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }

                AndroidView(
                    factory = { ctx ->
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)

                        WebView(ctx).apply {
                            webViewRef = this
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                setSupportZoom(true)
                                builtInZoomControls = true
                                displayZoomControls = false
                                // Strip "; wv" token so Google Accounts allows embedded OAuth sign-in
                                val defaultUa = WebSettings.getDefaultUserAgent(ctx)
                                userAgentString = defaultUa
                                    .replace("; wv)", ")")
                                    .replace("Version/4.0 ", "")
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean = false

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()
                                    if (!host.isNullOrBlank()) {
                                        currentHost = host
                                    }

                                    if (hasCompleted || url.isNullOrBlank()) return
                                    val isYouTubeMusic = url.startsWith("https://music.youtube.com")
                                    if (!isYouTubeMusic) return

                                    cookieManager.flush()
                                    val rawCookie = cookieManager.getCookie("https://music.youtube.com").orEmpty()
                                    val hasSapisid = rawCookie.contains("SAPISID", ignoreCase = true) ||
                                        rawCookie.contains("__Secure-3PAPISID", ignoreCase = true)
                                    if (!hasSapisid) return

                                    hasCompleted = true
                                    view?.evaluateJavascript(
                                        """
                                        (function() {
                                          try {
                                            if (typeof ytcfg !== 'undefined' && ytcfg.get) {
                                              return JSON.stringify({
                                                visitorData: ytcfg.get('VISITOR_DATA') || '',
                                                dataSyncId: ytcfg.get('DATASYNC_ID') || '',
                                                sessionIndex: String(ytcfg.get('SESSION_INDEX') || '0')
                                              });
                                            }
                                          } catch (e) {}
                                          return '{}';
                                        })();
                                        """.trimIndent()
                                    ) { rawResult ->
                                        var visitorData: String? = null
                                        var dataSyncId: String? = null
                                        var authUser: String? = null

                                        runCatching {
                                            val unquoted = Json.parseToJsonElement(rawResult).jsonPrimitive.contentOrNull
                                            if (!unquoted.isNullOrBlank()) {
                                                val obj = Json.parseToJsonElement(unquoted).jsonObject
                                                visitorData = obj["visitorData"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                                                dataSyncId = obj["dataSyncId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                                                authUser = obj["sessionIndex"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                                            }
                                        }

                                        onAuthCaptured(
                                            CapturedYouTubeAuth(
                                                cookie = rawCookie,
                                                visitorData = visitorData,
                                                dataSyncId = dataSyncId,
                                                authUser = authUser
                                            )
                                        )
                                    }
                                }
                            }

                            loadUrl(GOOGLE_YT_MUSIC_LOGIN_URL)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SurfaceVoid)
                )
            }
        }
    }
}
