package com.hyprdevs.mymoney.ui.webview

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewComponent(
    url: String,
    onProgressChange: (Int) -> Unit,
    onLoadingChange: (Boolean) -> Unit,
    onFileChoose: (ValueCallback<Array<Uri>>?) -> Unit
) {
    var webView: WebView? by remember { mutableStateOf(null) }
    var canGoBack by remember { mutableStateOf(false) }

    BackHandler(enabled = canGoBack) {
        webView?.goBack()
    }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                
                setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    allowFileAccess = true
                    allowContentAccess = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    javaScriptCanOpenWindowsAutomatically = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    
                    // IMPORTANT: Force links to open in the same window to maintain back history
                    setSupportMultipleWindows(false)
                }

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        try {
                            super.onPageStarted(view, url, favicon)
                            onLoadingChange(true)
                            onProgressChange(5)
                        } catch (e: Exception) {}
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        try {
                            super.onPageFinished(view, url)
                            onLoadingChange(false)
                            // Update the back state whenever a page finishes loading
                            canGoBack = view?.canGoBack() ?: false
                        } catch (e: Exception) {}
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val requestUrl = request?.url?.toString() ?: return false
                        return if (requestUrl.startsWith("http://") || requestUrl.startsWith("https://")) {
                            if (requestUrl.contains("money.hyprdevs.com")) {
                                // For internal links, stay in app and same window
                                false
                            } else {
                                // For external links, open in browser
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(requestUrl)))
                                true
                            }
                        } else {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(requestUrl)))
                                true
                            } catch (e: Exception) {
                                false
                            }
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        super.onProgressChanged(view, newProgress)
                        onProgressChange(newProgress)
                    }

                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        onFileChoose(filePathCallback)
                        return true
                    }
                }

                setDownloadListener { downloadUrl, _, _, _, _ ->
                    val intent = Intent(Intent.ACTION_VIEW)
                    intent.data = Uri.parse(downloadUrl)
                    context.startActivity(intent)
                }

                loadUrl(url)
                webView = this
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
