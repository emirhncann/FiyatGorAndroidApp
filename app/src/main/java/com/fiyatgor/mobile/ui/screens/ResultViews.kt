package com.fiyatgor.mobile.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fiyatgor.mobile.R
import com.fiyatgor.mobile.data.AppMode
import com.fiyatgor.mobile.data.models.ExtraField
import com.fiyatgor.mobile.data.models.PriceResponse
import java.text.NumberFormat
import java.util.Locale

private val Ink = Color(0xFF0F172A)
private val Muted = Color(0xFF64748B)
private val Panel = Color(0xFFF1F5F9)
private val Indigo = Color(0xFF4F46E5)
private val Blue = Color(0xFF2563EB)
private val Green = Color(0xFF059669)
private val Red = Color(0xFFDC2626)

private val AccentBrush = Brush.linearGradient(listOf(Indigo, Blue))
private val CardShape = RoundedCornerShape(32.dp)
private val TileShape = RoundedCornerShape(20.dp)

private val priceFormat = NumberFormat.getNumberInstance(Locale("tr", "TR")).apply {
    minimumFractionDigits = 2
    maximumFractionDigits = 2
}

private val pointFormat = NumberFormat.getNumberInstance(Locale("tr", "TR")).apply {
    minimumFractionDigits = 0
    maximumFractionDigits = 2
}

private fun currencySymbolFor(unit: String?): String = when (unit?.trim()?.uppercase()) {
    "TL", "TRY" -> "₺"
    "USD", "$" -> "$"
    "EUR", "€" -> "€"
    "GBP", "£" -> "£"
    else -> ""
}

/** Sonuç, yükleniyor ve hata durumlarının arkasındaki koyu gradyan zemin. */
@Composable
internal fun ResultBackground(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF0B1120), Color(0xFF1E1B4B), Color(0xFF0F172A))))
            .background(
                Brush.radialGradient(
                    colors = listOf(Indigo.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset.Zero,
                    radius = 1400f,
                ),
            ),
    )
}

/** Kartın hafifçe büyüyerek ve belirerek gelmesi. */
@Composable
private fun EnterAnimation(key: Any, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
    }
    Box(
        modifier = modifier.graphicsLayer {
            val value = progress.value
            alpha = value.coerceIn(0f, 1f)
            scaleX = 0.92f + 0.08f * value
            scaleY = 0.92f + 0.08f * value
        },
    ) {
        content()
    }
}

@Composable
private fun ResultCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = CardShape,
        color = Color.White,
        contentColor = Ink,
        modifier = modifier.shadow(32.dp, CardShape),
    ) {
        content()
    }
}

/** Kartın ne kadar süre sonra kapanacağını gösteren ince çubuk. */
@Composable
private fun DismissBar(key: Any, durationMs: Long) {
    val remaining = remember(key) { Animatable(1f) }
    LaunchedEffect(key) {
        remaining.animateTo(0f, tween(durationMs.toInt(), easing = LinearEasing))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(Panel),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(remaining.value)
                .fillMaxHeight()
                .background(AccentBrush),
        )
    }
}

@Composable
internal fun ScanResultView(response: PriceResponse, mode: AppMode, dismissAfterMs: Long) {
    if (!response.found) {
        MessageCard(
            key = response,
            icon = Icons.Filled.SearchOff,
            title = stringResource(
                if (mode == AppMode.PUAN) R.string.home_not_found_point else R.string.home_not_found,
            ),
            detail = response.barcode,
        )
        return
    }

    EnterAnimation(key = response, modifier = Modifier.fillMaxWidth(0.84f)) {
        ResultCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (mode == AppMode.PUAN) PointContent(response) else PriceContent(response)
                }
                DismissBar(key = response, durationMs = dismissAfterMs)
            }
        }
    }
}

@Composable
private fun PriceContent(response: PriceResponse) {
    val imageBytes = remember(response.productImage) { decodeDataUri(response.productImage) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(24.dp),
    ) {
        if (imageBytes != null) {
            Box(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .heightIn(min = 300.dp)
                    .clip(TileShape)
                    .background(Panel)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageBytes)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(268.dp),
                )
            }
            Spacer(Modifier.width(28.dp))
        }

        // Görsel yoksa içerik ortalanır.
        val align = if (imageBytes != null) Alignment.Start else Alignment.CenterHorizontally
        val textAlign = if (imageBytes != null) TextAlign.Start else TextAlign.Center

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            horizontalAlignment = align,
        ) {
            Text(
                text = response.productName.orEmpty(),
                fontSize = 38.sp,
                lineHeight = 46.sp,
                fontWeight = FontWeight.Bold,
                textAlign = textAlign,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(text = response.barcode, fontSize = 16.sp, color = Muted, letterSpacing = 1.sp)
            Spacer(Modifier.height(20.dp))
            PricePanel(response)
            if (!response.extra.isNullOrEmpty()) {
                Spacer(Modifier.height(16.dp))
                ExtraTiles(response.extra)
            }
        }
    }
}

@Composable
private fun PricePanel(response: PriceResponse) {
    val symbol = currencySymbolFor(response.unit)
    val parts = response.price?.let { priceFormat.format(it).split(",") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(AccentBrush)
            .padding(horizontal = 28.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "FİYAT",
            fontSize = 15.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.8f),
        )
        Row {
            Text(
                text = parts?.getOrNull(0) ?: "-",
                fontSize = 100.sp,
                lineHeight = 108.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                modifier = Modifier.alignByBaseline(),
            )
            if (parts != null) {
                Text(
                    text = "," + parts.getOrElse(1) { "00" } + if (symbol.isNotEmpty()) " $symbol" else "",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        if (symbol.isEmpty() && !response.unit.isNullOrBlank()) {
            Text(text = response.unit, fontSize = 18.sp, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

/** Puan modu: müşteri paneli, tek satırda puan ve TL karşılığı, altında ek bilgiler. */
@Composable
private fun PointContent(response: PriceResponse) {
    val name = response.productName.orEmpty().ifBlank { "-" }
    val initials = remember(name) {
        name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.take(1) }
            .uppercase(Locale("tr", "TR"))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AccentBrush)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = initials, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(Modifier.width(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hoş geldiniz",
                    fontSize = 18.sp,
                    color = Color.White.copy(alpha = 0.8f),
                )
                Text(
                    text = name,
                    fontSize = 38.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Kart No: ${response.barcode}",
                    fontSize = 17.sp,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }
        }

        Column(modifier = Modifier.padding(24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StatTile(
                    label = "Puanınız",
                    value = response.point?.let { pointFormat.format(it) } ?: "-",
                    valueColor = Blue,
                    valueSize = 76.sp,
                    modifier = Modifier.weight(1f),
                )
                if (response.pointAmount != null) {
                    StatTile(
                        label = "TL karşılığı",
                        value = "${priceFormat.format(response.pointAmount)} ₺",
                        valueColor = Green,
                        valueSize = 76.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (!response.extra.isNullOrEmpty()) {
                Spacer(Modifier.height(16.dp))
                ExtraTiles(response.extra)
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valueColor: Color,
    valueSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(TileShape)
            .background(Panel)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = label, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Muted)
        Text(
            text = value,
            fontSize = valueSize,
            lineHeight = valueSize * 1.15f,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            maxLines = 1,
        )
    }
}

/** Ek alanlar ikişerli kutular halinde. */
@Composable
private fun ExtraTiles(extras: List<ExtraField>, spacing: Dp = 12.dp) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        extras.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                pair.forEach { field ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Panel)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(text = field.label, fontSize = 13.sp, color = Muted)
                        Text(
                            text = field.value,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageCard(key: Any, icon: ImageVector, title: String, detail: String? = null) {
    EnterAnimation(key = key) {
        ResultCard(modifier = Modifier.widthIn(min = 420.dp, max = 640.dp)) {
            Column(
                modifier = Modifier.padding(horizontal = 48.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(Red.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = Red, modifier = Modifier.size(52.dp))
                }
                Spacer(Modifier.height(20.dp))
                Text(text = title, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                if (!detail.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = detail, fontSize = 17.sp, color = Muted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
internal fun ErrorView(message: String) {
    MessageCard(key = message, icon = Icons.Filled.WifiOff, title = message)
}

@Composable
internal fun LoadingView() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Color.White, strokeWidth = 5.dp, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(20.dp))
        Text(text = "Sorgulanıyor...", fontSize = 20.sp, color = Color.White.copy(alpha = 0.85f))
    }
}

private fun decodeDataUri(dataUri: String?): ByteArray? {
    val base64Part = dataUri?.substringAfter(",", missingDelimiterValue = "").orEmpty()
    if (base64Part.isEmpty()) return null
    return runCatching { android.util.Base64.decode(base64Part, android.util.Base64.DEFAULT) }.getOrNull()
}
