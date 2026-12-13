package com.kylecorry.trail_sense.tools.qr.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kylecorry.andromeda.bitmaps.decodeImage
import com.kylecorry.andromeda.qr.QRCodeGenerator
import com.kylecorry.trail_sense.shared.generated.resources.Res
import com.kylecorry.trail_sense.shared.generated.resources.qr_code
import com.kylecorry.trail_sense.shared.generated.resources.qr_text_too_long
import com.kylecorry.trail_sense.shared.text.appString
import com.kylecorry.trail_sense.shared.views.compose.AppHost
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseInstrumentScaffold
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseShape
import com.kylecorry.trail_sense.shared.views.compose.TrailSenseSpacing
import kotlin.math.floor

// At one pixel per module the PNG renderer rounds the finder squares into adjoining modules.
// Sample the center of each larger square to recover a sharp, monochrome grid.
private const val SAMPLE_SIZE = 6

@Composable
fun QRShareScreen(title: String, text: String, modifier: Modifier = Modifier) {
    val tooLongMessage = appString(Res.string.qr_text_too_long)
    LaunchedEffect(text) {
        if (text.length > QR_SHARE_MAX_LENGTH) AppHost.current().snackbar(tooLongMessage)
    }
    val qr = remember(text) {
        decodeImage(QRCodeGenerator.png(text.take(QR_SHARE_MAX_LENGTH), pixelsPerModule = SAMPLE_SIZE))
    }
    val description = appString(Res.string.qr_code)
    TrailSenseInstrumentScaffold(title = title, modifier = modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(TrailSenseSpacing.lg), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.widthIn(max = 420.dp).aspectRatio(1f)
                    .clip(RoundedCornerShape(TrailSenseShape.groupOuter))
                    .background(Color.White)
                    .semantics { contentDescription = description }
            ) {
                // Reserve four clear modules on every edge. Transparent pixels can have black RGB.
                val side = qr.width / SAMPLE_SIZE
                val available = size.minDimension / (side + 8)
                val module = if (available >= 1f) floor(available) else available
                val left = floor((size.width - side * module) / 2f)
                val top = floor((size.height - side * module) / 2f)
                fun isDark(x: Int, y: Int): Boolean {
                    val pixel = qr[x * SAMPLE_SIZE + SAMPLE_SIZE / 2, y * SAMPLE_SIZE + SAMPLE_SIZE / 2]
                    return (pixel ushr 24) >= 128 && (pixel and 0xff) < 128
                }
                for (y in 0 until side) {
                    var x = 0
                    while (x < side) {
                        if (!isDark(x, y)) {
                            x++
                            continue
                        }
                        val start = x
                        while (x < side && isDark(x, y)) x++
                        drawRect(Color.Black, Offset(left + start * module, top + y * module), Size((x - start) * module, module))
                    }
                }
            }
        }
    }
}
