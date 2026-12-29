package com.fiyatgor.mobile.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.io.File

/** Arka plan küçük bir kopyadan üretilir: hem ucuz hem de her Android sürümünde çalışır. */
internal const val BACKDROP_WIDTH_PX = 96

/** Ekranı tamamen kaplayan, bulanık ve hafif karartılmış arka plan. */
@Composable
internal fun BlurredBackdrop(bitmap: Bitmap?, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(Color(0xFF0F172A))) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.30f)),
        )
    }
}

/** Resim dosyasını küçülterek okur ve bulanıklaştırır (IO thread'inde çağrılmalı). */
internal fun loadBlurredImage(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / (sample * 2) >= BACKDROP_WIDTH_PX) sample *= 2
    val decoded = BitmapFactory.decodeFile(
        file.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sample },
    ) ?: return null

    val height = (BACKDROP_WIDTH_PX * decoded.height / decoded.width).coerceAtLeast(1)
    return boxBlur(Bitmap.createScaledBitmap(decoded, BACKDROP_WIDTH_PX, height, true))
}

/** Üç geçişli kutu bulanıklığı (Gauss'a yakın sonuç verir). */
internal fun boxBlur(source: Bitmap, radius: Int = 3, passes: Int = 3): Bitmap {
    val width = source.width
    val height = source.height
    var input = IntArray(width * height)
    source.getPixels(input, 0, width, 0, 0, width, height)
    var output = IntArray(width * height)

    fun blurLines(lineCount: Int, lineLength: Int, lineStep: Int, pixelStep: Int) {
        for (line in 0 until lineCount) {
            for (i in 0 until lineLength) {
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (k in (i - radius).coerceAtLeast(0)..(i + radius).coerceAtMost(lineLength - 1)) {
                    val color = input[line * lineStep + k * pixelStep]
                    r += color shr 16 and 0xFF
                    g += color shr 8 and 0xFF
                    b += color and 0xFF
                    count++
                }
                output[line * lineStep + i * pixelStep] =
                    (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
            }
        }
        input = output.also { output = input }
    }

    repeat(passes) {
        blurLines(lineCount = height, lineLength = width, lineStep = width, pixelStep = 1)
        blurLines(lineCount = width, lineLength = height, lineStep = 1, pixelStep = width)
    }

    return Bitmap.createBitmap(input, width, height, Bitmap.Config.ARGB_8888)
}
