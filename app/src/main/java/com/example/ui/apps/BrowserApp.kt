package com.example.ui.apps

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.BrowserTab
import com.example.data.model.FfvLanguage
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import com.example.window.spatialScrollTarget
import java.net.URLEncoder
import java.util.UUID

private const val DEFAULT_HOME_URL = "https://www.google.com"

private fun resolveInputToUrl(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return DEFAULT_HOME_URL
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
    val looksLikeDomain = !trimmed.contains(' ') && trimmed.contains('.')
    return if (looksLikeDomain) {
        "https://$trimmed"
    } else {
        "https://www.google.com/search?q=${URLEncoder.encode(trimmed, "UTF-8")}"
    }
}

/**
 * Fully functional multi-tab Android WebView browser inside a floating FFV window.
 * Supports real website loading, Google search, navigation, zoom, progress, and
 * touchless two-finger scrolling via MediaPipe.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserApp(
    language: FfvLanguage,
    windowZOrder: Int,
    onFeedbackClick: () -> Unit
) {
    val context = LocalContext.current
    val tabs = remember {
        mutableStateListOf(
            BrowserTab(
                id = UUID.randomUUID().toString(),
                title = "Google",
                url = DEFAULT_HOME_URL
            )
        )
    }
    var activeTabId by remember { mutableStateOf(tabs.first().id) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var addressText by remember(activeTabId) { mutableStateOf(activeTab.url) }
    var urlInputFocused by remember { mutableStateOf(false) }

    val webViews = remember { mutableStateMapOf<String, WebView>() }

    // Cleanly destroy all WebViews when window closes
    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv ->
                runCatching {
                    wv.stopLoading()
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    wv.destroy()
                }
            }
            webViews.clear()
        }
    }

    fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx >= 0) tabs[idx] = transform(tabs[idx])
    }

    fun getOrCreateWebView(tab: BrowserTab): WebView {
        webViews[tab.id]?.let { return it }
        return WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                textZoom = tab.zoomPercent
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    return uri.scheme != "http" && uri.scheme != "https"
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    updateTab(tab.id) {
                        it.copy(
                            url = url ?: it.url,
                            isLoading = true,
                            progress = 15,
                            canGoBack = view?.canGoBack() == true,
                            canGoForward = view?.canGoForward() == true
                        )
                    }
                    if (activeTabId == tab.id && !urlInputFocused && url != null) {
                        addressText = url
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    updateTab(tab.id) {
                        it.copy(
                            title = view?.title?.takeIf { t -> t.isNotBlank() } ?: it.title,
                            url = url ?: it.url,
                            isLoading = false,
                            progress = 100,
                            canGoBack = view?.canGoBack() == true,
                            canGoForward = view?.canGoForward() == true
                        )
                    }
                    if (activeTabId == tab.id && !urlInputFocused && url != null) {
                        addressText = url
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    updateTab(tab.id) {
                        it.copy(progress = newProgress, isLoading = newProgress < 100)
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        updateTab(tab.id) { it.copy(title = title) }
                    }
                }
            }
            loadUrl(tab.url)
            webViews[tab.id] = this
        }
    }

    LaunchedEffect(activeTab.url) {
        if (!urlInputFocused) addressText = activeTab.url
    }

    val activeWebView = remember(activeTab.id) { getOrCreateWebView(activeTab) }
    var webViewVersion by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Tab strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.25f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEach { tab ->
                val selected = tab.id == activeTab.id
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .widthIn(min = 96.dp, max = 160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) FfvIceBlue.copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.06f)
                        )
                        .spatialClickTarget("browser_tab_${tab.id}", windowZOrder + 5) {
                            onFeedbackClick()
                            activeTabId = tab.id
                            webViewVersion++
                        }
                        .clickable {
                            activeTabId = tab.id
                            webViewVersion++
                        }
                        .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                ) {
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) FfvWhite else FfvWhiteSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (tabs.size > 1) {
                                val old = webViews.remove(tab.id)
                                runCatching {
                                    old?.stopLoading()
                                    (old?.parent as? ViewGroup)?.removeView(old)
                                    old?.destroy()
                                }
                                tabs.remove(tab)
                                if (activeTabId == tab.id) {
                                    activeTabId = tabs.last().id
                                    webViewVersion++
                                }
                            } else {
                                activeWebView.loadUrl(DEFAULT_HOME_URL)
                            }
                        },
                        modifier = Modifier.spatialClickTarget("browser_close_tab_${tab.id}", windowZOrder + 6) {
                            if (tabs.size > 1) {
                                val old = webViews.remove(tab.id)
                                runCatching {
                                    old?.stopLoading()
                                    (old?.parent as? ViewGroup)?.removeView(old)
                                    old?.destroy()
                                }
                                tabs.remove(tab)
                                if (activeTabId == tab.id) {
                                    activeTabId = tabs.last().id
                                    webViewVersion++
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Lap bezárása",
                            tint = FfvMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // New Tab Button
            IconButton(
                onClick = {
                    onFeedbackClick()
                    val newTab = BrowserTab(
                        id = UUID.randomUUID().toString(),
                        title = if (language == FfvLanguage.HU) "Új lap" else "New tab",
                        url = DEFAULT_HOME_URL
                    )
                    tabs.add(newTab)
                    activeTabId = newTab.id
                    webViewVersion++
                },
                modifier = Modifier
                    .testTag("browser_new_tab")
                    .spatialClickTarget("browser_new_tab", windowZOrder + 5) {
                        val newTab = BrowserTab(
                            id = UUID.randomUUID().toString(),
                            title = if (language == FfvLanguage.HU) "Új lap" else "New tab",
                            url = DEFAULT_HOME_URL
                        )
                        tabs.add(newTab)
                        activeTabId = newTab.id
                        webViewVersion++
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Új lap",
                    tint = FfvIceBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Address bar + Nav controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (activeWebView.canGoBack()) activeWebView.goBack() },
                enabled = activeTab.canGoBack,
                modifier = Modifier.spatialClickTarget("browser_back", windowZOrder + 5) {
                    if (activeWebView.canGoBack()) activeWebView.goBack()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Vissza",
                    tint = if (activeTab.canGoBack) FfvWhite else FfvMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = { if (activeWebView.canGoForward()) activeWebView.goForward() },
                enabled = activeTab.canGoForward,
                modifier = Modifier.spatialClickTarget("browser_fwd", windowZOrder + 5) {
                    if (activeWebView.canGoForward()) activeWebView.goForward()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Előre",
                    tint = if (activeTab.canGoForward) FfvWhite else FfvMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // URL / Google search input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = FfvMuted,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                BasicTextField(
                    value = addressText,
                    onValueChange = {
                        urlInputFocused = true
                        addressText = it
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = FfvWhite),
                    cursorBrush = SolidColor(FfvIceBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            urlInputFocused = false
                            activeWebView.loadUrl(resolveInputToUrl(addressText))
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("browser_url_input")
                )
            }

            IconButton(
                onClick = { activeWebView.reload() },
                modifier = Modifier.spatialClickTarget("browser_refresh", windowZOrder + 5) {
                    activeWebView.reload()
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Frissítés",
                    tint = FfvWhiteSoft,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = { activeWebView.loadUrl(DEFAULT_HOME_URL) },
                modifier = Modifier.spatialClickTarget("browser_home", windowZOrder + 5) {
                    activeWebView.loadUrl(DEFAULT_HOME_URL)
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Kezdőlap",
                    tint = FfvWhiteSoft,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Loading indicator
        if (activeTab.isLoading) {
            LinearProgressIndicator(
                progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = FfvIceBlue,
                trackColor = Color.Transparent
            )
        }

        // Quick bookmarks + Zoom strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "Google" to "https://www.google.com",
                    "Wikipedia" to "https://hu.wikipedia.org",
                    "YouTube" to "https://m.youtube.com",
                    "Időkép" to "https://www.idokep.hu"
                ).forEach { (label, url) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = FfvIceBlue,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .spatialClickTarget("bm_$label", windowZOrder + 5) {
                                activeWebView.loadUrl(url)
                            }
                            .clickable { activeWebView.loadUrl(url) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        val next = (activeTab.zoomPercent - 15).coerceAtLeast(60)
                        activeWebView.settings.textZoom = next
                        updateTab(activeTab.id) { it.copy(zoomPercent = next) }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomOut,
                        contentDescription = "Kicsinyítés",
                        tint = FfvWhiteSoft,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "${activeTab.zoomPercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = FfvMuted
                )
                IconButton(
                    onClick = {
                        val next = (activeTab.zoomPercent + 15).coerceAtMost(200)
                        activeWebView.settings.textZoom = next
                        updateTab(activeTab.id) { it.copy(zoomPercent = next) }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Nagyítás",
                        tint = FfvWhiteSoft,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Real Android WebView Container with two-finger hand-tracking scroll hook
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
                .spatialScrollTarget("browser_webview_${activeTab.id}", windowZOrder + 4) { dyPx ->
                    activeWebView.scrollBy(0, (dyPx * 1.4f).toInt())
                }
        ) {
            androidx.compose.runtime.key(activeTab.id) {
                AndroidView(
                    factory = { viewCtx ->
                        (activeWebView.parent as? ViewGroup)?.removeView(activeWebView)
                        activeWebView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
