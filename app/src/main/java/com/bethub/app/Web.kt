package com.bethub.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

fun normalizeUrl(t: String): String {
    val s = t.trim()
    return if (s.startsWith("http", ignoreCase = true)) s else "https://$s"
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Pop-ups stay inside the same page; fullscreen video works. */
class VideoChrome(private val activity: Activity?) : WebChromeClient() {
    private var customView: View? = null
    private var callback: WebChromeClient.CustomViewCallback? = null
    var onProgress: (Int) -> Unit = {}

    override fun onProgressChanged(view: WebView, newProgress: Int) { onProgress(newProgress) }

    override fun onShowCustomView(view: View, cb: WebChromeClient.CustomViewCallback) {
        val decor = activity?.window?.decorView as? FrameLayout
        if (decor == null || customView != null) { cb.onCustomViewHidden(); return }
        customView = view
        callback = cb
        decor.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    override fun onHideCustomView() {
        val decor = activity?.window?.decorView as? FrameLayout
        customView?.let { decor?.removeView(it) }
        customView = null
        callback?.onCustomViewHidden()
        callback = null
    }

    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
        val temp = WebView(view.context)
        temp.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                view.loadUrl(request.url.toString())
                return true
            }
        }
        val transport = resultMsg.obj as WebView.WebViewTransport
        transport.webView = temp
        resultMsg.sendToTarget()
        return true
    }
}

/** One live page per site, so several sites can stay open at once. */
object WebCache {
    private val map = mutableMapOf<String, WebView>()

    @SuppressLint("SetJavaScriptEnabled")
    fun get(ctx: Context, site: Site): WebView = map.getOrPut(site.id) {
        WebView(ctx).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.setSupportMultipleWindows(true)
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = VideoChrome(ctx.findActivity())
            webViewClient = WebViewClient()
            loadUrl(normalizeUrl(site.url))
        }
    }

    fun forget(id: String) {
        map.remove(id)?.destroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(site: Site, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val wv = remember(site.id) { WebCache.get(ctx, site) }
    var address by remember { mutableStateOf(wv.url ?: normalizeUrl(site.url)) }
    var progress by remember { mutableIntStateOf(0) }

    BackHandler { if (wv.canGoBack()) wv.goBack() else onClose() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopAppBar(
            title = { Text(site.name, maxLines = 1) },
            navigationIcon = { TextButton(onClick = onClose) { Text("Close") } },
            actions = {
                IconButton(onClick = { if (wv.canGoBack()) wv.goBack() }) { Icon(Icons.Filled.ArrowBack, "Back") }
                IconButton(onClick = { if (wv.canGoForward()) wv.goForward() }) { Icon(Icons.Filled.ArrowForward, "Forward") }
                IconButton(onClick = { wv.reload() }) { Icon(Icons.Filled.Refresh, "Reload") }
                IconButton(onClick = {
                    wv.url?.let { u -> ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Icon(Icons.Filled.Share, "Open in browser") }
            }
        )
        OutlinedTextField(
            value = address, onValueChange = { address = it }, singleLine = true,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { wv.loadUrl(normalizeUrl(address)) }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
        )
        if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.webViewClient = object : WebViewClient() {
                    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                        address = url
                    }
                }
                (wv.webChromeClient as? VideoChrome)?.onProgress = { progress = it }
                wv
            }
        )
    }
}
