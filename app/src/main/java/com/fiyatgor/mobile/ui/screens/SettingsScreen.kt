package com.fiyatgor.mobile.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.memory.MemoryCache
import coil.request.ErrorResult
import coil.request.ImageRequest
import com.fiyatgor.mobile.BuildConfig
import com.fiyatgor.mobile.data.ApiClient
import com.fiyatgor.mobile.data.AppMode
import com.fiyatgor.mobile.data.ImageLoaderProvider
import com.fiyatgor.mobile.data.LicensePreferences
import com.fiyatgor.mobile.data.MediaSyncManager
import com.fiyatgor.mobile.data.NetworkResult
import com.fiyatgor.mobile.data.PreferencesManager
import com.fiyatgor.mobile.data.models.ParamEntry
import com.fiyatgor.mobile.data.models.ParamEntryValidator
import com.fiyatgor.mobile.data.safeApiCall
import kotlinx.coroutines.launch

private sealed class TestState {
    data object Idle : TestState()
    data object Testing : TestState()
    data class Success(val sqlConnected: Boolean) : TestState()
    data class Failure(val message: String) : TestState()
}

private sealed class LogoRefreshState {
    data object Idle : LogoRefreshState()
    data object Refreshing : LogoRefreshState()
    data object Success : LogoRefreshState()
    data class Failure(val message: String) : LogoRefreshState()
}

@OptIn(ExperimentalMaterial3Api::class, coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToVersionInfo: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    val licensePrefs = remember { LicensePreferences(context) }
    val scope = rememberCoroutineScope()

    val deviceId = remember {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: ""
    }

    var ip by remember { mutableStateOf(prefs.serverIp) }
    var port by remember { mutableStateOf(prefs.serverPort) }
    var licenseKey by remember { mutableStateOf(licensePrefs.licenseKey) }
    var extraParams by remember { mutableStateOf(prefs.extraParams) }
    var appMode by remember { mutableStateOf(prefs.appMode) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }
    var kioskEnabled by remember { mutableStateOf(prefs.kioskEnabled) }
    var kioskMessage by remember { mutableStateOf<String?>(null) }
    var testState by remember { mutableStateOf<TestState>(TestState.Idle) }
    var logoRefreshState by remember { mutableStateOf<LogoRefreshState>(LogoRefreshState.Idle) }

    LaunchedEffect(Unit) {
        extraParams = prefs.extraParams
    }

    fun savableExtraParams(): List<ParamEntry>? {
        val hasInvalidName = extraParams.any {
            it.name.isNotBlank() && !ParamEntryValidator.isValidName(it.name)
        }
        if (hasInvalidName) return null

        val hasIncomplete = extraParams.any {
            (it.name.isNotBlank() && it.value.isBlank()) || (it.name.isBlank() && it.value.isNotBlank())
        }
        if (hasIncomplete) return null

        return extraParams.filter { it.name.isNotBlank() && it.value.isNotBlank() }
    }

    fun persistSettings(): Boolean {
        val paramsToSave = savableExtraParams() ?: return false
        prefs.serverIp = ip
        prefs.serverPort = port
        prefs.extraParams = paramsToSave
        prefs.appMode = appMode
        licensePrefs.licenseKey = licenseKey
        extraParams = paramsToSave
        // IP/port veya ekstra parametre değişince medya grubu da değişebilir.
        scope.launch { MediaSyncManager.get(context).sync() }
        return true
    }

    fun persistSettingsError(): String? {
        if (extraParams.any { it.name.isNotBlank() && !ParamEntryValidator.isValidName(it.name) }) {
            return "Geçersiz parametre adı var, düzeltin"
        }
        if (extraParams.any {
                (it.name.isNotBlank() && it.value.isBlank()) || (it.name.isBlank() && it.value.isNotBlank())
            }
        ) {
            return "Parametre adı ve değeri birlikte doldurulmalı"
        }
        return null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
            )
        },
    ) { padding: PaddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("Çalışma Modu", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = appMode == AppMode.FIYAT,
                    onClick = { appMode = AppMode.FIYAT },
                    label = { Text("Fiyat Modu") },
                )
                Spacer(Modifier.width(12.dp))
                FilterChip(
                    selected = appMode == AppMode.PUAN,
                    onClick = { appMode = AppMode.PUAN },
                    label = { Text("Puan Modu") },
                )
            }
            Text(
                text = "Kaydet'e basınca geçerli olur.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it },
                label = { Text("Sunucu IP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter(Char::isDigit) },
                label = { Text("Port") },
                placeholder = { Text(PreferencesManager.DEFAULT_PORT) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = licenseKey,
                onValueChange = { licenseKey = it },
                label = { Text("Lisans Anahtarı") },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = deviceId,
                onValueChange = {},
                readOnly = true,
                label = { Text("Cihaz ID") },
                trailingIcon = {
                    IconButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("deviceId", deviceId))
                        copiedMessage = "Kopyalandı"
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Kopyala")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            copiedMessage?.let {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Text("Ekstra Parametreler", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Tanımlanan parametreler her fiyat sorgusuna otomatik eklenir (örn. sube=0001).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            extraParams.forEachIndexed { index, entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = entry.name,
                            onValueChange = { newName ->
                                extraParams = extraParams.toMutableList().also {
                                    it[index] = entry.copy(name = newName)
                                }
                            },
                            label = { Text("Parametre Adı") },
                            isError = ParamEntryValidator.nameError(entry.name) != null,
                            supportingText = ParamEntryValidator.nameError(entry.name)?.let { error ->
                                { Text(error, color = MaterialTheme.colorScheme.error) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = entry.value,
                            onValueChange = { newValue ->
                                extraParams = extraParams.toMutableList().also {
                                    it[index] = entry.copy(value = newValue)
                                }
                            },
                            label = { Text("Değer") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    IconButton(
                        onClick = {
                            extraParams = extraParams.toMutableList().also { it.removeAt(index) }
                        },
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = "Sil")
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            TextButton(
                onClick = {
                    extraParams = extraParams + ParamEntry()
                },
            ) {
                Text("+ Parametre Ekle")
            }

            Spacer(Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    val error = persistSettingsError()
                    if (error != null) {
                        saveMessage = error
                    } else if (persistSettings()) {
                        saveMessage = "Ayarlar kaydedildi"
                    }
                }) {
                    Text("Kaydet")
                }
                Spacer(Modifier.width(16.dp))
                Button(onClick = {
                    val error = persistSettingsError()
                    if (error != null) {
                        testState = TestState.Failure(error)
                        return@Button
                    }
                    if (!persistSettings()) {
                        testState = TestState.Failure("Ayarlar kaydedilemedi")
                        return@Button
                    }
                    testState = TestState.Testing
                    scope.launch {
                        val apiService = ApiClient.getInstance(context)
                        when (val result = safeApiCall { apiService.getHealth() }) {
                            is NetworkResult.Success -> testState = TestState.Success(result.data.sqlConnected)
                            is NetworkResult.Timeout -> testState = TestState.Failure(result.messageRes)
                            is NetworkResult.NoConnection -> testState = TestState.Failure(result.messageRes)
                            is NetworkResult.ServerError -> testState = TestState.Failure(result.messageRes)
                            is NetworkResult.Unknown -> testState = TestState.Failure(result.messageRes)
                        }
                    }
                }) {
                    Text("Bağlantıyı Test Et")
                }
                Spacer(Modifier.width(16.dp))
                TestResultBadge(testState)
            }

            saveMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (it.contains("kaydedildi")) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kiosk Modu", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (kioskEnabled)
                            "Açık — ana ekran/geri tuşları engellendi"
                        else
                            "Kapalı — normal navigasyon aktif",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = kioskEnabled,
                    onCheckedChange = { enabled ->
                        kioskEnabled = enabled
                        prefs.kioskEnabled = enabled
                        val activity = context as? android.app.Activity
                        if (enabled) {
                            try {
                                activity?.startLockTask()
                                kioskMessage = "Kiosk modu açık. Çıkmak için önce Ayarlar'dan kapatman gerekir."
                            } catch (e: Exception) {
                                kioskEnabled = false
                                prefs.kioskEnabled = false
                                kioskMessage = "Kiosk modu bu cihazda başlatılamadı: ${e.message}"
                            }
                        } else {
                            try {
                                activity?.stopLockTask()
                            } catch (_: Exception) { }
                            kioskMessage = "Kiosk modu kapatıldı."
                        }
                    },
                )
            }
            kioskMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (kioskEnabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    logoRefreshState = LogoRefreshState.Refreshing
                    scope.launch {
                        val imageLoader = ImageLoaderProvider.get(context)
                        val logoUrl = ApiClient.logoUrl(context)
                        // Eski logoyu bellek ve disk cache'inden temizleyip yeniden indiriyoruz
                        // ki sunucudaki güncel görsel Ana Ekran'a döner dönmez görünsün.
                        imageLoader.memoryCache?.remove(MemoryCache.Key(logoUrl))
                        imageLoader.diskCache?.remove(logoUrl)
                        val result = imageLoader.execute(ImageRequest.Builder(context).data(logoUrl).build())
                        logoRefreshState = if (result is ErrorResult) {
                            LogoRefreshState.Failure(result.throwable.message ?: "Logo güncellenemedi")
                        } else {
                            LogoRefreshState.Success
                        }
                    }
                }) {
                    Text("Logoyu Güncelle")
                }
                Spacer(Modifier.width(16.dp))
                LogoRefreshBadge(logoRefreshState)
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNavigateToVersionInfo)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Versiyon Bilgisi", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Sürüm ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TestResultBadge(state: TestState) {
    when (state) {
        is TestState.Idle -> Unit
        is TestState.Testing -> Text("Test ediliyor...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        is TestState.Success -> Surface(color = Color(0xFF2E7D32), shape = MaterialTheme.shapes.small) {
            Text(
                text = if (state.sqlConnected) "Bağlantı OK" else "Bağlantı OK (SQL bağlı değil)",
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        is TestState.Failure -> Surface(color = Color(0xFFC62828), shape = MaterialTheme.shapes.small) {
            Text(
                text = state.message,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun LogoRefreshBadge(state: LogoRefreshState) {
    when (state) {
        is LogoRefreshState.Idle -> Unit
        is LogoRefreshState.Refreshing -> Text("Güncelleniyor...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        is LogoRefreshState.Success -> Surface(color = Color(0xFF2E7D32), shape = MaterialTheme.shapes.small) {
            Text(
                text = "Logo güncellendi",
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        is LogoRefreshState.Failure -> Surface(color = Color(0xFFC62828), shape = MaterialTheme.shapes.small) {
            Text(
                text = state.message,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}
