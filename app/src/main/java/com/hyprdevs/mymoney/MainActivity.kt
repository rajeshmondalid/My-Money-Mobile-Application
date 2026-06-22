package com.hyprdevs.mymoney

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.hyprdevs.mymoney.ui.common.OfflineScreen
import com.hyprdevs.mymoney.ui.theme.MyMoneyTheme
import com.hyprdevs.mymoney.ui.webview.WebViewComponent
import com.hyprdevs.mymoney.utils.BiometricHelper

class MainActivity : FragmentActivity() {

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        filePathCallback?.onReceiveValue(uris.toTypedArray())
        filePathCallback = null
    }

    private val isAuthenticatedState = mutableStateOf(false)
    private val authErrorMessage = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        
        splashScreen.setKeepOnScreenCondition {
            !isAuthenticatedState.value
        }
        
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()

        val biometricHelper = BiometricHelper(this)
        
        setContent {
            MyMoneyTheme {
                val isAuthenticated by remember { isAuthenticatedState }
                val errorMessage by remember { authErrorMessage }
                var isOnline by remember { mutableStateOf(isNetworkAvailable()) }
                
                val startUrl = remember { 
                    val data: Uri? = intent?.data
                    data?.toString() ?: intent.getStringExtra("url") ?: "https://money.hyprdevs.com"
                }

                fun triggerAuth() {
                    authErrorMessage.value = null
                    try {
                        if (biometricHelper.isBiometricAvailable()) {
                            biometricHelper.showBiometricPrompt(
                                activity = this@MainActivity,
                                onSuccess = { 
                                    isAuthenticatedState.value = true 
                                    authErrorMessage.value = null
                                },
                                onError = { code, err -> 
                                    if (code != androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED && 
                                        code != androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                                        authErrorMessage.value = "Authentication Error: $err"
                                    } else {
                                        authErrorMessage.value = "Authentication Cancelled"
                                    }
                                },
                                onFailed = {
                                    authErrorMessage.value = "Authentication Failed. Please try again."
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
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color.White).systemBarsPadding().padding(24.dp),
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
                                    onClick = { triggerAuth() },
                                    modifier = Modifier.fillMaxWidth().height(60.dp),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Text(
                                        "RE-AUTHENTICATE",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.2.sp
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(16.dp))
                                
                                Text(
                                    text = "Unlock your wallet to continue",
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
}
