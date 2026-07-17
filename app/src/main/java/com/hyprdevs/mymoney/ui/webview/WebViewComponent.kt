package com.hyprdevs.mymoney.ui.webview

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewComponent(
    url: String,
    onProgressChange: (Int) -> Unit,
    onLoadingChange: (Boolean) -> Unit,
    onFileChoose: (ValueCallback<Array<Uri>>?) -> Unit
) {
    val context = LocalContext.current
    var webView: WebView? by remember { mutableStateOf(null) }
    var canGoBack by remember { mutableStateOf(false) }

    // Permission launcher for Notifications (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    BackHandler(enabled = canGoBack) {
        webView?.goBack()
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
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
                    
                    userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                    
                    setSupportMultipleWindows(false)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        safeBrowsingEnabled = true
                    }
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
                            canGoBack = view?.canGoBack() ?: false
                            
                            // 3. Dynamic Theme Syncing
                            // Extract theme color from website (requires meta tag 'theme-color')
                            view?.evaluateJavascript(
                                "(function() { " +
                                "var meta = document.querySelector('meta[name=\"theme-color\"]');" +
                                "return meta ? meta.content : null;" +
                                "})()"
                            ) { colorStr ->
                                if (colorStr != null && colorStr != "null" && colorStr.isNotEmpty()) {
                                    try {
                                        val cleanColor = colorStr.replace("\"", "")
                                        val colorInt = android.graphics.Color.parseColor(cleanColor)
                                        val activity = context as? Activity
                                        activity?.window?.let { window ->
                                            window.statusBarColor = colorInt
                                            window.navigationBarColor = colorInt
                                            // Adjust icons contrast
                                            val isDark = (0.299 * android.graphics.Color.red(colorInt) + 0.587 * android.graphics.Color.green(colorInt) + 0.114 * android.graphics.Color.blue(colorInt)) < 128
                                            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !isDark
                                            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = !isDark
                                        }
                                    } catch (e: Exception) {}
                                }
                            }
                        } catch (e: Exception) {}
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val requestUrl = request?.url?.toString() ?: return false
                        return if (requestUrl.startsWith("http://") || requestUrl.startsWith("https://")) {
                            if (requestUrl.contains("money.hyprdevs.com") || requestUrl.contains("accounts.google.com")) {
                                false
                            } else {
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

                    override fun onPermissionRequest(request: PermissionRequest?) {
                        request?.grant(request.resources)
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
