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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.fiyatgor.mobile.R
import com.fiyatgor.mobile.data.ApiClient
import com.fiyatgor.mobile.data.ImageLoaderProvider
import com.fiyatgor.mobile.data.LicenseExpiryHelper
import com.fiyatgor.mobile.data.LicensePreferences
import com.fiyatgor.mobile.data.NetworkResult
import com.fiyatgor.mobile.data.PreferencesManager
import com.fiyatgor.mobile.data.models.ExtraField
import com.fiyatgor.mobile.data.models.PriceResponse
import com.fiyatgor.mobile.data.safeApiCall
import com.fiyatgor.mobile.ui.components.ConnectionStatus
import com.fiyatgor.mobile.ui.components.ConnectionStatusDot
import com.fiyatgor.mobile.util.VibratorHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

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
    val scope = rememberCoroutineScope()
    val vibrator = remember { VibratorHelper(context) }
    var expiryWarningMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        expiryWarningMessage = LicenseExpiryHelper.warningMessage(licensePrefs.expiresAt)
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

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {

        // Üst header şeridi: sol tarafta bağlantı durumu (3 kez dokununca ayarlara gider),
        // sağ tarafta statik Fiyatgör logosu (API'den asla çekilmez).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.09f)
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(
                    HeaderColor,
                    shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                )
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable {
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
            Box(modifier = Modifier.weight(1f))
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = null,
                modifier = Modifier.height(72.dp),
            )
        }

        expiryWarningMessage?.let { warning ->
            Surface(
                color = Color(0xFFFFF3E0),
                modifier = Modifier.fillMaxWidth(),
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

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {

            // Merkez içerik: müşteri logosu / ipucu, ya da tarama sonucu. İkisi de ekranın
            // aynı yüzdesel "sahne" alanında ortalanır, böylece duruma göre yerleşim kaymaz.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) {
                        // Ekranın herhangi bir yerine dokununca barkod input'u focus alır;
                        // sonuç gösteriliyorsa aynı zamanda beklemeden ana ekrana döner.
                        if (homeState is HomeState.Result) {
                            homeState = HomeState.Idle
                        }
                        scannerEditText?.requestFocus()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = homeState,
                    animationSpec = tween(80),
                    label = "home_content",
                ) { state ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (state) {
                            is HomeState.Idle -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    CustomerLogoOrHint()
                                    Spacer(modifier = Modifier.fillMaxHeight(0.04f))
                                    Text(
                                        text = stringResource(R.string.home_scan_caption),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            is HomeState.Loading -> LoadingView()
                            is HomeState.Result -> ScanResultView(state.response)
                            is HomeState.Error -> ErrorView(state.message)
                        }
                    }
                }
            }

            // Sprint 4: bağlantı koptuğunda üstte kalıcı uyarı banner'ı.
            if (connectionStatus == ConnectionStatus.RED) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .clickable(onClick = onNavigateToSettings),
                ) {
                    Text(
                        text = stringResource(R.string.home_offline_banner),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            // Sprint 3: HID/cihaz-üstü barkod okuyucu için görünmez native EditText. Cihaz
            // tarayıcı servisleri (ör. iData) taranan metni InputConnection üzerinden klasik
            // View'lara enjekte ediyor - Compose'un BasicTextField'ı bunu güvenilir almadığı
            // için AndroidView interop ile gerçek bir EditText kullanıyoruz.
            AndroidView(
                modifier = Modifier.size(1.dp),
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

        // Sabit footer şeridi — barkod/sonuç akışından bağımsız, her zaman altta görünür.
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(HeaderColor)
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
    }
}

@Composable
private fun CustomerLogoOrHint() {
    val context = LocalContext.current
    val imageLoader = remember { ImageLoaderProvider.get(context) }
    val logoUrl = remember { ApiClient.logoUrl(context) }

    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context).data(logoUrl).build(),
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .fillMaxHeight(0.7f)
            .wrapContentSize(),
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

@Composable
private fun LoadingView() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Sorgulanıyor...",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorView(message: String) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        modifier = Modifier.fillMaxWidth(0.75f).wrapContentHeight(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Cancel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private val ImageBoxShape = RoundedCornerShape(16.dp)

private fun currencySymbolFor(unit: String?): String = when (unit?.trim()?.uppercase()) {
    "TL", "TRY" -> "₺"
    "USD", "$"  -> "$"
    "EUR", "€"  -> "€"
    "GBP", "£"  -> "£"
    else        -> ""
}

private val numberFormat = NumberFormat.getNumberInstance(Locale("tr", "TR")).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}

@Composable
private fun ProductImageBox(productImage: String?) {
    val imageBytes = remember(productImage) {
        if (productImage.isNullOrBlank()) return@remember null
        try {
            val base64Part = productImage.substringAfter(",", missingDelimiterValue = "")
            if (base64Part.isEmpty()) null
            else android.util.Base64.decode(base64Part, android.util.Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }

    if (imageBytes == null) return

    Box(
        modifier = Modifier
            .size(240.dp)
            .clip(ImageBoxShape),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(imageBytes)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ExtraFieldsList(extras: List<ExtraField>?) {
    if (extras.isNullOrEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        extras.forEachIndexed { index, field ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = field.label,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = field.value,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (index < extras.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun ScanResultView(response: PriceResponse) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .wrapContentHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
        ) {
            if (response.found) {
                // Üst satır: ürün görseli + ürün bilgileri
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!response.productImage.isNullOrBlank()) {
                        ProductImageBox(productImage = response.productImage)
                        Spacer(modifier = Modifier.width(20.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Bulundu",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF2E7D32),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = response.productName.orEmpty(),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                val symbol = currencySymbolFor(response.unit)
                val priceColor = MaterialTheme.colorScheme.primary
                val priceText = response.price?.let { value ->
                    val number = numberFormat.format(value)
                    val parts = number.split(",")
                    val intPart = parts.getOrElse(0) { number }
                    val decPart = parts.getOrElse(1) { "00" }
                    buildAnnotatedString {
                        withStyle(SpanStyle(
                            fontSize = 96.sp,
                            fontWeight = FontWeight.Bold,
                            color = priceColor,
                        )) {
                            append(intPart)
                        }
                        withStyle(SpanStyle(
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = priceColor,
                            baselineShift = BaselineShift(0f),
                        )) {
                            append(",$decPart")
                            if (symbol.isNotEmpty()) append(" $symbol")
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (priceText != null) {
                        Text(
                            text = priceText,
                            lineHeight = 104.sp,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Text(
                            text = "-",
                            fontSize = 96.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                if (symbol.isEmpty()) {
                    response.unit?.let {
                        Text(
                            text = it,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (!response.extra.isNullOrEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    ExtraFieldsList(response.extra)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cancel,
                        contentDescription = null,
                        tint = Color(0xFFC62828),
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.home_not_found),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color(0xFFC62828),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
