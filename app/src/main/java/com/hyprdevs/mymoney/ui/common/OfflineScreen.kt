package com.hyprdevs.mymoney.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hyprdevs.mymoney.R

import androidx.compose.foundation.isSystemInDarkTheme

@Composable
fun OfflineScreen(onRetry: () -> Unit) {
    val isDarkMode = isSystemInDarkTheme()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_wallet_logo),
                contentDescription = "App Logo",
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .heightIn(max = 280.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = "Oops! No Internet",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Please check your connection and try again to access your wallet.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(48.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(0.6f),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(text = "Retry Connection", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
