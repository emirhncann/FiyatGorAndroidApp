package com.fiyatgor.mobile.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fiyatgor.mobile.R
import com.fiyatgor.mobile.data.LicenseLockManager
import com.fiyatgor.mobile.data.LicenseValidator
import com.fiyatgor.mobile.data.models.LicenseResult
import kotlinx.coroutines.launch

private val LockScreenHeaderColor = Color(0xFF1C2331)
private const val CONTACT_INFO =
    "Bolu Bilgi Teknolojileri San. ve Tic. Ltd. Şti  •  0 374 606 06 65  •  info@boluteknoloji.com"

@Composable
fun LockScreen(
    message: String,
    onNavigateToSettings: () -> Unit,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var displayMessage by remember(message) { mutableStateOf(message) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LockScreenHeaderColor)
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier.height(72.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.height(64.dp),
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Lisans Gerekli",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = displayMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 480.dp),
                )
                Spacer(Modifier.height(32.dp))

                if (isRefreshing) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(24.dp))
                }

                Button(
                    enabled = !isRefreshing,
                    onClick = {
                        isRefreshing = true
                        scope.launch {
                            when (val result = LicenseValidator.validate(context)) {
                                is LicenseResult.Valid, is LicenseResult.GraceValid -> {
                                    LicenseLockManager.clearLock(context)
                                    onUnlocked()
                                }
                                else -> {
                                    displayMessage = LicenseValidator.messageFor(result)
                                }
                            }
                            isRefreshing = false
                        }
                    },
                ) {
                    Text("Lisansı Yenile")
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    enabled = !isRefreshing,
                    onClick = onNavigateToSettings,
                ) {
                    Text("Ayarlar")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LockScreenHeaderColor)
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = CONTACT_INFO,
                    fontSize = 12.sp,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White,
                )
            }
        }
    }
}
