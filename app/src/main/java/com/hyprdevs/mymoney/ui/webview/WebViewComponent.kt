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
import androidx.fragment.app.FragmentActivity
import com.hyprdevs.mymoney.utils.BiometricHelper

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewComponent(
    url: String,
    reloadTrigger: Int = 0,
    onProgressChange: (Int) -> Unit,
    onLoadingChange: (Boolean) -> Unit,
    onError: (Boolean) -> Unit = {},
    onFileChoose: (ValueCallback<Array<Uri>>?) -> Unit
) {
    val context = LocalContext.current
    var webView: WebView? by remember { mutableStateOf(null) }
    var canGoBack by remember { mutableStateOf(false) }

    LaunchedEffect(reloadTrigger) {
        if (reloadTrigger > 0) {
            webView?.reload()
        }
    }

    // Permission launcher for Notifications (Android 13+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    // Pending Permission Request for WebChromeClient (Microphone, Camera, etc.)
    var pendingPermissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }

    val webPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val currentRequest = pendingPermissionRequest
        if (currentRequest != null) {
            val allGranted = permissions.values.all { it }
            if (allGranted) {
                currentRequest.grant(currentRequest.resources)
            } else {
                currentRequest.deny()
            }
            pendingPermissionRequest = null
        }
    }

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
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                
                // Add JavaScript Interface for Native Sharing
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun share(text: String) {
                        val sendIntent: Intent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, text)
                            type = "text/plain"
                        }
                        val shareIntent = Intent.createChooser(sendIntent, null)
                        ctx.startActivity(shareIntent)
                    }
                }, "AndroidShare")

                // Add JavaScript Interface for Biometric Authentication
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun authenticateBiometric(action: String, payload: String) {
                        val activity = ctx as? FragmentActivity
                        activity?.runOnUiThread {
                            BiometricHelper(ctx).showBiometricPrompt(
                                activity = activity,
                                title = "Authentication Required",
                                subtitle = "Please verify your identity to continue",
                                onSuccess = {
                                    post {
                                        evaluateJavascript(
                                            "window.onBiometricSuccess('$action', '$payload')",
                                            null
                                        )
                                    }
                                },
                                onError = { _, _ -> },
                                onFailed = { }
                            )
                        }
                    }
                }, "AndroidBridge")



                CookieManager.getInstance().let { cm ->
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                }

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
                    setGeolocationEnabled(true)
                    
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
                            canGoBack = view?.canGoBack() ?: false
                            
                            // Inject polyfill for Web Share API
                            view?.evaluateJavascript(
                                """
                                if (navigator.share === undefined) {
                                    navigator.share = function(data) {
                                        if (data && (data.text || data.url)) {
                                            var shareText = (data.title ? data.title + '\n' : '') + (data.text || '') + (data.url ? ' ' + data.url : '');
                                            if (window.AndroidShare) {
                                                window.AndroidShare.share(shareText);
                                                return Promise.resolve();
                                            }
                                        }
                                        return Promise.reject(new Error('Share failed'));
                                    };
                                }
                                """.trimIndent(), null
                            )

                            // Dynamic Theme Syncing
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
                                            val isDark = (0.299 * android.graphics.Color.red(colorInt) + 0.587 * android.graphics.Color.green(colorInt) + 0.114 * android.graphics.Color.blue(colorInt)) < 128
                                            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !isDark
                                            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = !isDark
                                        }
                                    } catch (e: Exception) {}
                                }
                            }
                        } catch (e: Exception) {}
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            onError(true)
                            onLoadingChange(false)
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: android.net.http.SslError?
                    ) {
                        handler?.proceed()
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val requestUrl = request?.url?.toString() ?: return false
                        
                        if (requestUrl.startsWith("whatsapp://") || 
                            requestUrl.startsWith("intent://") || 
                            requestUrl.startsWith("mailto:") ||
                            requestUrl.startsWith("tel:") ||
                            requestUrl.startsWith("sms:") ||
                            requestUrl.startsWith("digilocker://") ||
                            requestUrl.startsWith("upi://")) {
                            try {
                                val intent = Intent.parseUri(requestUrl, Intent.URI_INTENT_SCHEME)
                                context.startActivity(intent)
                                return true
                            } catch (e: Exception) {
                                return false
                            }
                        }

                        if (requestUrl.startsWith("http://") || requestUrl.startsWith("https://")) {
                            // Load all web links directly inside the app's WebView
                            return false
                        }

                        return try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(requestUrl)))
                            true
                        } catch (e: Exception) {
                            false
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        super.onProgressChanged(view, newProgress)
                        onProgressChange(newProgress)
                        if (newProgress >= 80) {
                            onLoadingChange(false)
                        }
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
                        if (request == null) return

                        val neededPermissions = mutableListOf<String>()
                        for (resource in request.resources) {
                            if (resource == PermissionRequest.RESOURCE_AUDIO_CAPTURE) {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                    neededPermissions.add(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            if (resource == PermissionRequest.RESOURCE_VIDEO_CAPTURE) {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                    neededPermissions.add(Manifest.permission.CAMERA)
                                }
                            }
                        }

                        if (neededPermissions.isNotEmpty()) {
                            pendingPermissionRequest = request
                            webPermissionLauncher.launch(neededPermissions.toTypedArray())
                        } else {
                            request.grant(request.resources)
                        }
                    }

                    override fun onGeolocationPermissionsShowPrompt(
                        origin: String?,
                        callback: GeolocationPermissions.Callback?
                    ) {
                        callback?.invoke(origin, true, false)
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
