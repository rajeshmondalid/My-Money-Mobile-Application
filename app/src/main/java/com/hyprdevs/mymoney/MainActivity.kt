package com.hyprdevs.mymoney

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.webkit.ValueCallback
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.core.view.WindowCompat
import com.hyprdevs.mymoney.ui.theme.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.hyprdevs.mymoney.ui.common.OfflineScreen
import com.hyprdevs.mymoney.ui.theme.MyMoneyTheme
import com.hyprdevs.mymoney.ui.webview.WebViewComponent
import com.hyprdevs.mymoney.utils.BiometricHelper
import java.io.File

class MainActivity : FragmentActivity() {

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        filePathCallback?.onReceiveValue(uris.toTypedArray())
        filePathCallback = null
    }

    private val isAuthenticatedState = mutableStateOf(false)
    private val isAuthTriggered = mutableStateOf(false)
    private val authErrorMessage = mutableStateOf<String?>(null)
    private val isWebReadyState = mutableStateOf(false)
    private val webViewReloadTrigger = mutableStateOf(0)
    private val hasWebError = mutableStateOf(false)
    
    // Auto-lock timer logic
    private var lastPausedTime: Long = 0
    private val AUTO_LOCK_THRESHOLD = 600_000L // 10 minutes

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        
        splashScreen.setKeepOnScreenCondition {
            !isAuthTriggered.value
        }
        
        // Removed FLAG_SECURE to allow screenshots
        enableEdgeToEdge()

        val biometricHelper = BiometricHelper(this)

        // Lifecycle observer for Auto-lock
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                lastPausedTime = System.currentTimeMillis()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                if (lastPausedTime > 0 && System.currentTimeMillis() - lastPausedTime > AUTO_LOCK_THRESHOLD) {
                    isAuthenticatedState.value = false
                    isAuthTriggered.value = true
                }
            }
        })

        // Root & Emulator Check
        if (isDeviceRooted() || isEmulator()) {
             Toast.makeText(this, "Security Warning: Device might be compromised", Toast.LENGTH_LONG).show()
        }
        
        setContent {
            MyMoneyTheme {
                val isAuthenticated by remember { isAuthenticatedState }
                val isWebReady by remember { isWebReadyState }
                val reloadTrigger by remember { webViewReloadTrigger }
                val errorMessage by remember { authErrorMessage }
                var isOnline by remember { mutableStateOf(isNetworkAvailable()) }
                val view = LocalView.current
                
                val startUrl = remember { 
                    val intentUrl = intent.getStringExtra("url")
                    val intentData = intent.data?.toString()
                    intentData ?: intentUrl ?: "https://money.hyprdevs.com"
                }

                fun triggerAuth() {
                    authErrorMessage.value = null
                    isAuthTriggered.value = true
                    
                    try {
                        if (biometricHelper.isBiometricAvailable()) {
                            biometricHelper.showBiometricPrompt(
                                activity = this@MainActivity,
                                onSuccess = { 
                                    isAuthenticatedState.value = true 
                                    authErrorMessage.value = null
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                },
                                onError = { code, err -> 
                                    if (code != androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED && 
                                        code != androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                                        authErrorMessage.value = "Auth Error: $err"
                                    } else {
                                        authErrorMessage.value = "Authentication Cancelled"
                                    }
                                },
                                onFailed = {
                                    authErrorMessage.value = "Authentication Failed. Try again."
                                    view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                                }
                            )
                        } else {
                            isAuthenticatedState.value = true 
                        }
                    } catch (e: Exception) {
                        isAuthenticatedState.value = true
                    }
                }

                LaunchedEffect(Unit) {
                    triggerAuth()
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // 1. WebView (Always exists once authenticated but hidden until ready)
                        if (isAuthenticated) {
                            Box(modifier = Modifier.fillMaxSize().systemBarsPadding().background(MaterialTheme.colorScheme.background)) {
                                val hasError by remember { hasWebError }
                                if (isOnline && !hasError) {
                                    WebViewComponent(
                                        url = startUrl,
                                        reloadTrigger = reloadTrigger,
                                        onProgressChange = { },
                                        onLoadingChange = { loading ->
                                            if (!loading) {
                                                isWebReadyState.value = true
                                            }
                                        },
                                        onError = { error ->
                                            hasWebError.value = error
                                        },
                                        onFileChoose = { callback ->
                                            filePathCallback = callback
                                            fileChooserLauncher.launch("*/*")
                                        }
                                    )
                                } else {
                                    OfflineScreen(onRetry = {
                                        isOnline = isNetworkAvailable()
                                        hasWebError.value = false
                                        webViewReloadTrigger.value++
                                        isWebReadyState.value = false
                                    })
                                }
                            }
                        }

                        // 2. Loading / Auth / Transition Layer (Overlays the WebView)
                        var showOverlay by remember { mutableStateOf(true) }

                        LaunchedEffect(isAuthenticated, isWebReady) {
                            if (isAuthenticated && isWebReady) {
                                kotlinx.coroutines.delay(800) // Professional hold
                                showOverlay = false
                            } else {
                                showOverlay = true
                            }
                        }

                        if (showOverlay) {
                            LogoTransitionOverlay(
                                isAuthenticated = isAuthenticated,
                                isWebReady = isWebReady,
                                errorMessage = errorMessage,
                                onUnlockClick = { triggerAuth() },
                                onRetryClick = {
                                    webViewReloadTrigger.value++
                                    isWebReadyState.value = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
        return when {
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
            else -> false
        }
    }

    private fun isDeviceRooted(): Boolean {
        val paths = arrayOf(
            "/system/app/Superuser.apk", "/sbin/su", "/system/bin/su", "/system/xbin/su",
            "/data/local/xbin/su", "/data/local/bin/su", "/system/sd/xbin/su",
            "/system/bin/failsafe/su", "/data/local/su", "/su/bin/su"
        )
        for (path in paths) {
            if (File(path).exists()) return true
        }
        return false
    }

    private fun isEmulator(): Boolean {
        return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
                || Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.startsWith("unknown")
                || Build.HARDWARE.contains("goldfish")
                || Build.HARDWARE.contains("ranchu")
                || Build.MODEL.contains("google_sdk")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86")
                || Build.MANUFACTURER.contains("Genymotion")
                || Build.PRODUCT.contains("sdk_google")
                || Build.PRODUCT.contains("google_sdk")
                || Build.PRODUCT.contains("sdk")
                || Build.PRODUCT.contains("sdk_x86")
                || Build.PRODUCT.contains("vbox86p")
                || Build.PRODUCT.contains("emulator")
                || Build.PRODUCT.contains("simulator")
    }
}

@Composable
fun LogoTransitionOverlay(
    isAuthenticated: Boolean,
    isWebReady: Boolean,
    errorMessage: String?,
    onUnlockClick: () -> Unit,
    onRetryClick: () -> Unit
) {
    val isDarkMode = isSystemInDarkTheme()
    val scale = remember { Animatable(0.8f) }
    val alpha = remember { Animatable(1f) }
    var showRetryButton by remember { mutableStateOf(false) }
    
    // Continuous breathing animation while loading
    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    // Timer for Retry Button
    LaunchedEffect(isAuthenticated, isWebReady) {
        if (isAuthenticated && !isWebReady) {
            showRetryButton = false
            kotlinx.coroutines.delay(10000) // 10 seconds
            if (!isWebReady) {
                showRetryButton = true
            }
        } else {
            showRetryButton = false
        }
    }

    // Handle initial entry animation
    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        )
    }

    // Handle fade out only when EVERYTHING is ready
    LaunchedEffect(isAuthenticated, isWebReady) {
        if (isAuthenticated && isWebReady) {
            kotlinx.coroutines.delay(300) // Small buffer for smoothness
            alpha.animateTo(0f, tween(600))
        }
    }

    // Ensure status/nav bar icons are dark on the white background in both Light and Dark mode
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        window?.let {
            it.statusBarColor = android.graphics.Color.WHITE
            it.navigationBarColor = android.graphics.Color.WHITE
            WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = true
            WindowCompat.getInsetsController(it, view).isAppearanceLightNavigationBars = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha.value)
            .background(Color.White), // Always white background for fingerprint/login page in both Light and Dark mode!
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(24.dp)
                .systemBarsPadding()
        ) {
            // App Opening / Login Logo (logo_nobg.png)
            Image(
                painter = painterResource(id = R.drawable.logo_nobg),
                contentDescription = "My Wallet Logo",
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .heightIn(max = 320.dp)
                    .scale(if (isAuthenticated && !isWebReady) breathingScale else scale.value),
                contentScale = ContentScale.Fit
            )

            if (!isAuthenticated) {
                Spacer(modifier = Modifier.height(36.dp))
                
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = Color.Red,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Button(
                    onClick = { onUnlockClick() },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        "UNLOCK WALLET",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Secure authentication required",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF666666)
                )
            } else if (!isWebReady) {
                // Loading state after auth
                Spacer(modifier = Modifier.height(32.dp))
                
                if (showRetryButton) {
                    OutlinedButton(
                        onClick = { onRetryClick() },
                        modifier = Modifier.fillMaxWidth(0.7f).height(50.dp),
                        shape = MaterialTheme.shapes.medium,
                        border = ButtonDefaults.outlinedButtonBorder.copy(brush = SolidColor(MaterialTheme.colorScheme.primary))
                    ) {
                        Text(
                            "RETRY SYNCING",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Syncing your wallet...",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}
