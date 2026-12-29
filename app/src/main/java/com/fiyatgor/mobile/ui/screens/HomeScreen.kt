package com.fiyatgor.mobile.ui.screens

import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.fiyatgor.mobile.R
import com.fiyatgor.mobile.data.ApiClient
import com.fiyatgor.mobile.data.AppMode
import com.fiyatgor.mobile.data.ImageLoaderProvider
import com.fiyatgor.mobile.data.LicenseExpiryHelper
import com.fiyatgor.mobile.data.LicensePreferences
import com.fiyatgor.mobile.data.MediaSyncManager
import com.fiyatgor.mobile.data.NetworkResult
import com.fiyatgor.mobile.data.PreferencesManager
import com.fiyatgor.mobile.data.models.PriceResponse
import com.fiyatgor.mobile.data.safeApiCall
import com.fiyatgor.mobile.ui.components.ConnectionStatus
import com.fiyatgor.mobile.ui.components.ConnectionStatusDot
import com.fiyatgor.mobile.ui.components.MediaSlideshow
import com.fiyatgor.mobile.util.VibratorHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed class HomeState {
    data object Idle : HomeState()
    data object Loading : HomeState()
    data class Result(val response: PriceResponse) : HomeState()
    data class Error(val message: String) : HomeState()
}

private const val HEALTH_POLL_INTERVAL_MS = 15_000L
private const val HEALTH_SLOW_THRESHOLD_MS = 2_000L
private const val RESULT_AUTO_DISMISS_MS = 6_000L
private const val TRIPLE_TAP_WINDOW_MS = 700L
private const val TRIPLE_TAP_COUNT = 3
private const val FAST_SCAN_MAX_DURATION_MS = 2_000L
private const val FAST_SCAN_IDLE_GAP_MS = 15L

private val HeaderColor = Color(0xFF1C2331)

@Composable
fun HomeScreen(onNavigateToSettings: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    val licensePrefs = remember { LicensePreferences(context) }
    val mediaSync = remember { MediaSyncManager.get(context) }
    val mediaItems by mediaSync.playlist.collectAsState()
    val scope = rememberCoroutineScope()
    val vibrator = remember { VibratorHelper(context) }
    var expiryWarningMessage by remember { mutableStateOf<String?>(null) }
    var appMode by remember { mutableStateOf(prefs.appMode) }

    LaunchedEffect(Unit) {
        expiryWarningMessage = LicenseExpiryHelper.warningMessage(licensePrefs.expiresAt)
    }

    // Ayarlar'dan dönüşte / resume'da medya sync (NavHost Home'u dispose etmez).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appMode = prefs.appMode
                scope.launch { mediaSync.sync() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Geri tuşu/gesture'ını yut — kiosk modunda ana ekrana çıkışı engeller.
    BackHandler(enabled = true) { }

    var connectionStatus by remember { mutableStateOf(ConnectionStatus.RED) }
    var homeState by remember { mutableStateOf<HomeState>(HomeState.Idle) }
    var barcodeInput by remember { mutableStateOf("") }
    var inputStartTime by remember { mutableLongStateOf(0L) }
    var tapCount by remember { mutableStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }
    // Cihazın kendi tarayıcı servisi (ör. iData) klasik bir EditText'in InputConnection'ına
    // metin enjekte ediyor; Compose'un BasicTextField'ı bu enjeksiyonu güvenilir şekilde
    // almadığından gizli input olarak native EditText kullanıyoruz (AndroidView interop).
    var scannerEditText by remember { mutableStateOf<EditText?>(null) }

    fun submitBarcode(barcode: String) {
        val trimmed = barcode.trim()
        barcodeInput = ""
        scannerEditText?.setText("")
        if (trimmed.isNotEmpty()) {
            homeState = HomeState.Loading
            scope.launch {
                val apiService = ApiClient.getInstance(context)
                when (val result = safeApiCall { apiService.getPrice(prefs.priceQueryParams(trimmed)) }) {
                    is NetworkResult.Success -> {
                        homeState = HomeState.Result(result.data)
                        if (result.data.found) vibrator.found() else vibrator.notFound()
                    }
                    is NetworkResult.Timeout -> {
                        homeState = HomeState.Error("Sunucu yanıt vermedi (zaman aşımı)")
                        vibrator.notFound()
                    }
                    is NetworkResult.NoConnection -> {
                        homeState = HomeState.Error("Bağlantı yok — IP/port ayarlarını kontrol edin")
                        vibrator.notFound()
                    }
                    is NetworkResult.ServerError -> {
                        homeState = HomeState.Error("Sunucu hatası: ${result.messageRes}")
                        vibrator.notFound()
                    }
                    is NetworkResult.Unknown -> {
                        homeState = HomeState.Error("Bilinmeyen hata: ${result.messageRes}")
                        vibrator.notFound()
                    }
                }
            }
        }
        scannerEditText?.requestFocus()
    }

    // Sprint 2: periodic health check drives the connection status dot.
    LaunchedEffect(Unit) {
        val apiService = ApiClient.getInstance(context)
        while (true) {
            val start = System.currentTimeMillis()
            connectionStatus = when (val result = safeApiCall { apiService.getHealth() }) {
                is NetworkResult.Success -> {
                    val elapsed = System.currentTimeMillis() - start
                    if (elapsed < HEALTH_SLOW_THRESHOLD_MS && result.data.sqlConnected) {
                        ConnectionStatus.GREEN
                    } else {
                        ConnectionStatus.ORANGE
                    }
                }
                else -> ConnectionStatus.RED
            }
            delay(HEALTH_POLL_INTERVAL_MS)
        }
    }

    // Sprint 3: auto-revert to the logo/hint view a few seconds after a scan result or error.
    LaunchedEffect(homeState) {
        if (homeState is HomeState.Result || homeState is HomeState.Error) {
            delay(RESULT_AUTO_DISMISS_MS)
            homeState = HomeState.Idle
        }
    }

    // Loading sırasında da barkod input focus'ta kalsın.
    LaunchedEffect(homeState, scannerEditText) {
        if (homeState is HomeState.Idle || homeState is HomeState.Loading) {
            scannerEditText?.requestFocus()
        }
    }

    // Enter göndermeyen HID okuyucular: son karakterden sonra kısa bir boşluk (15ms) olunca
    // ve tüm giriş 3 saniyeden kısa sürede tamamlandıysa otomatik gönder.
    LaunchedEffect(barcodeInput) {
        if (barcodeInput.isNotEmpty()) {
            val captured = barcodeInput
            delay(FAST_SCAN_IDLE_GAP_MS)
            if (captured == barcodeInput && barcodeInput.isNotEmpty()) {
                val elapsed = System.currentTimeMillis() - inputStartTime
                if (elapsed < FAST_SCAN_MAX_DURATION_MS) {
                    submitBarcode(barcodeInput)
                }
            }
        }
    }

    val slideshowPaused = homeState !is HomeState.Idle
    val hasMedia = mediaItems.isNotEmpty()
    val overlayScrim = Color.Black.copy(alpha = 0.45f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (hasMedia) Color.White else MaterialTheme.colorScheme.background),
    ) {
        // --- 1) Medya / logo (en alt; zIndex 0) ---
        if (hasMedia) {
            MediaSlideshow(
                items = mediaItems,
                paused = slideshowPaused,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .graphicsLayer { alpha = if (slideshowPaused) 0f else 1f },
            )
        } else if (homeState is HomeState.Idle) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .padding(bottom = 36.dp),
            ) {
                CustomerLogoOrHint(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .fillMaxHeight(0.65f),
                )
            }
        }

        // --- 2) Boş alan tıklaması (chrome'un altında) ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) {
                    if (homeState is HomeState.Result) {
                        homeState = HomeState.Idle
                    }
                    scannerEditText?.requestFocus()
                },
        )

        // --- 3) Chrome overlay'ler (zIndex yüksek → PlayerView dokunmayı çalsa bile üstte) ---
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(2f)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .background(overlayScrim, RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clickable {
                        // Yedek: durum noktasına 3 kez dokununca da ayarlar
                        val now = System.currentTimeMillis()
                        tapCount = if (now - lastTapTime <= TRIPLE_TAP_WINDOW_MS) tapCount + 1 else 1
                        lastTapTime = now
                        if (tapCount >= TRIPLE_TAP_COUNT) {
                            tapCount = 0
                            onNavigateToSettings()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                ConnectionStatusDot(status = connectionStatus)
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .background(overlayScrim, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier.height(48.dp),
                )
            }
        }

        expiryWarningMessage?.let { warning ->
            Surface(
                color = Color(0xFFFFF3E0),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zIndex(2f)
                    .padding(top = 68.dp),
            ) {
                Text(
                    text = warning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE65100),
                )
            }
        }

        if (connectionStatus == ConnectionStatus.RED) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(2f)
                    .padding(top = if (expiryWarningMessage != null) 112.dp else 68.dp)
                    .clickable(onClick = onNavigateToSettings),
            ) {
                Text(
                    text = stringResource(R.string.home_offline_banner),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        // Sonuç ekranının zemini: üst/alt barların altında kalır, dokunmayı yutmaz.
        if (homeState !is HomeState.Idle) {
            ResultBackground(modifier = Modifier.zIndex(1.5f))
        }

        if (homeState !is HomeState.Idle) {
            Crossfade(
                targetState = homeState,
                animationSpec = tween(220),
                label = "home_overlay",
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3f),
            ) { state ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 80.dp, bottom = 36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (state) {
                        is HomeState.Idle -> Unit
                        is HomeState.Loading -> LoadingView()
                        is HomeState.Result -> ScanResultView(state.response, appMode, RESULT_AUTO_DISMISS_MS)
                        is HomeState.Error -> ErrorView(state.message)
                    }
                }
            }
        }

        if (homeState is HomeState.Idle) {
            Text(
                text = stringResource(
                    if (appMode == AppMode.PUAN) R.string.home_scan_caption_point else R.string.home_scan_caption,
                ),
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(2f)
                    .padding(bottom = 44.dp)
                    .background(overlayScrim, RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }

        // Sol alt: tek dokunuşla ayarlar (şifre diyaloğu açılır)
        IconButton(
            onClick = onNavigateToSettings,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .zIndex(4f)
                .padding(start = 12.dp, bottom = 36.dp)
                .background(overlayScrim, CircleShape)
                .size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Ayarlar",
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(2f)
                .background(HeaderColor.copy(alpha = if (hasMedia) 0.90f else 1f))
                .padding(vertical = 4.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Bolu Bilgi Teknolojileri San. ve Tic. Ltd. Şti  •  0 374 606 06 65  •  info@boluteknoloji.com",
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = Color.White,
            )
        }

        AndroidView(
            modifier = Modifier
                .align(Alignment.TopStart)
                .zIndex(5f)
                .size(1.dp),
            factory = { ctx ->
                EditText(ctx).apply {
                    background = null
                    isCursorVisible = false
                    setSingleLine(true)
                    showSoftInputOnFocus = false
                    imeOptions = EditorInfo.IME_ACTION_DONE
                    setTextColor(android.graphics.Color.TRANSPARENT)
                    setOnEditorActionListener { _, actionId, _ ->
                        if (actionId == EditorInfo.IME_ACTION_DONE) {
                            submitBarcode(text.toString())
                            true
                        } else {
                            false
                        }
                    }
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                        override fun afterTextChanged(s: Editable?) {
                            val rawValue = s?.toString().orEmpty()
                            if (rawValue.contains('\n') || rawValue.contains('\r') || rawValue.contains('\t')) {
                                submitBarcode(
                                    rawValue
                                        .replace("\n", "")
                                        .replace("\r", "")
                                        .replace("\t", ""),
                                )
                                return
                            }
                            val newValue = rawValue
                            if (barcodeInput.isEmpty() && newValue.isNotEmpty()) {
                                inputStartTime = System.currentTimeMillis()
                            }
                            barcodeInput = newValue
                        }
                    })
                }
            },
            update = { view -> scannerEditText = view },
        )
    }
}

@Composable
private fun CustomerLogoOrHint(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val imageLoader = remember { ImageLoaderProvider.get(context) }
    val logoUrl = remember { ApiClient.logoUrl(context) }

    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context).data(logoUrl).build(),
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.wrapContentSize(),
    ) {
        val painterState = painter.state
        when (painterState) {
            is coil.compose.AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
            is coil.compose.AsyncImagePainter.State.Loading -> SubcomposeAsyncImageContent()
            else -> Text(
                text = stringResource(R.string.home_scan_hint),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
