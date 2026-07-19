package com.hyprdevs.mymoney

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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    private val isSplashDismissed = mutableStateOf(false)
    private val authErrorMessage = mutableStateOf<String?>(null)
    
    // Auto-lock timer logic
    private var lastPausedTime: Long = 0
    private val AUTO_LOCK_THRESHOLD = 30_000L // 30 seconds

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        
        splashScreen.setKeepOnScreenCondition {
            !isSplashDismissed.value
        }
        
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()

        val biometricHelper = BiometricHelper(this)

        // Lifecycle observer for Auto-lock
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                lastPausedTime = System.currentTimeMillis()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                if (lastPausedTime > 0 && System.currentTimeMillis() - lastPausedTime > AUTO_LOCK_THRESHOLD) {
                    isAuthenticatedState.value = false
                    isSplashDismissed.value = true 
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
                val errorMessage by remember { authErrorMessage }
                var isOnline by remember { mutableStateOf(isNetworkAvailable()) }
                val view = LocalView.current
                
                val startUrl = remember { 
                    val data: Uri? = intent?.data
                    data?.toString() ?: intent.getStringExtra("url") ?: "https://money.hyprdevs.com"
                }

                fun triggerAuth() {
                    authErrorMessage.value = null
                    isSplashDismissed.value = true
                    
                    try {
                        if (biometricHelper.isBiometricAvailable()) {
                            biometricHelper.showBiometricPrompt(
                                activity = this@MainActivity,
                                onSuccess = { 
                                    isAuthenticatedState.value = true 
                                    authErrorMessage.value = null
                                    // Haptic Feedback on Success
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
                    color = if (isAuthenticated) MaterialTheme.colorScheme.background else Color.White
                ) {
                    if (isAuthenticated) {
                        Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                            if (isOnline) {
                                WebViewComponent(
                                    url = startUrl,
                                    onProgressChange = { },
                                    onLoadingChange = { },
                                    onFileChoose = { callback ->
                                        filePathCallback = callback
                                        fileChooserLauncher.launch("*/*")
                                    }
                                )
                            } else {
                                OfflineScreen(onRetry = {
                                    isOnline = isNetworkAvailable()
                                })
                            }
                        }
                    } else {
                        // LOCK SCREEN UI (Doubles as Branded Privacy Screen)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White)
                                .systemBarsPadding()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
                                    Image(
                                        painter = painterResource(id = R.drawable.my_money_no_bg),
                                        contentDescription = "App Logo",
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(24.dp))

                                if (errorMessage != null) {
                                    Text(
                                        text = errorMessage!!,
                                        color = Color.Red,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                }
                                
                                Button(
                                    onClick = { 
                                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        triggerAuth() 
                                    },
                                    modifier = Modifier.fillMaxWidth().height(60.dp),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Text(
                                        "UNLOCK WALLET",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.2.sp
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(16.dp))
                                
                                Text(
                                    text = "Secure authentication required",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                                
                                Spacer(modifier = Modifier.height(32.dp))
                            }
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
