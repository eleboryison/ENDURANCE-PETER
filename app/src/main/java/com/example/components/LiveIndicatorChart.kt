package com.example.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.Candle
import com.example.BollingerBandsState
import com.example.ui.theme.*
import kotlin.math.sqrt

@Composable
fun LiveIndicatorChart(
    asset: String,
    candles: List<Candle>,
    currentPrice: Double,
    showSMA: Boolean = true,
    showEMA: Boolean = true,
    showBB: Boolean = true,
    showRSI: Boolean = true,
    modifier: Modifier = Modifier
) {
    val visibleCandles = remember(candles) { candles.takeLast(32) }

    if (visibleCandles.size < 5) {
        Box(
            modifier = modifier
                .background(XylosSurface, RoundedCornerShape(16.dp))
                .border(1.dp, DividerColor, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "AWAITING PIPELINE TICK DATA...",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        return
    }

    // Colors
    val greenCandleColor = Color(0xFF00E676)
    val redCandleColor = Color(0xFFFF1744)
    val smaColor = Color(0xFFFF9100) // Amber/Orange
    val emaColor = Color(0xFF7C4DFF) // Purple
    val bbOuterColor = Color(0x7300B0FF) // Soft cyan
    val bbChannelColor = Color(0x1200B0FF) // Dappled cyan channel fill
    val rsiLineColor = Color(0xFFFF007F) // Vivid Pink

    // Precalculate SMAs, EMAs, BBs to match the index of visible candles
    // To calculate correctly for the visible 32 candles, we compute indices using the relative history
    val computedSma = remember(candles) {
        List(candles.size) { index ->
            calculateSMA(candles, index, 14)
        }
    }
    
    val computedEma = remember(candles) {
        List(candles.size) { index ->
            calculateEMA(candles, index, 9)
        }
    }

    val computedBB = remember(candles) {
        List(candles.size) { index ->
            calculateBollingerBands(candles, index, 20, 2.0)
        }
    }

    val computedRsi = remember(candles) {
        List(candles.size) { index ->
            calculateRSI(candles, index, 14)
        }
    }

    // Determine vertical scaling boundaries
    val visibleIndices = (candles.size - visibleCandles.size) until candles.size
    
    var maxVal = visibleCandles.maxOf { it.high }
    var minVal = visibleCandles.minOf { it.low }

    if (showSMA) {
        visibleIndices.forEach { idx ->
            if (idx in computedSma.indices) {
                maxVal = maxOf(maxVal, computedSma[idx])
                minVal = minOf(minVal, computedSma[idx])
            }
        }
    }

    if (showBB) {
        visibleIndices.forEach { idx ->
            if (idx in computedBB.indices) {
                val bb = computedBB[idx]
                maxVal = maxOf(maxVal, bb.upper)
                minVal = minOf(minVal, bb.lower)
            }
        }
    }

    val priceSpan = maxVal - minVal
    val paddingFactor = if (priceSpan > 0.0) priceSpan * 0.08 else 0.5
    val chartMax = maxVal + paddingFactor
    val chartMin = minVal - paddingFactor

    Column(
        modifier = modifier
            .background(XylosSurface, RoundedCornerShape(16.dp))
            .border(1.dp, DividerColor, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        // Main candlestick chart frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.3f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stepX = size.width / visibleCandles.size
                val gridLines = 4
                
                // 1. Draw horizontal analytical grid lines
                for (g in 0..gridLines) {
                    val y = size.height * (g.toFloat() / gridLines.toFloat())
                    drawLine(
                        color = DividerColor.copy(alpha = 0.4f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                    )
                }

                // 2. Draw Bollinger Bands fill channel
                if (showBB && candles.size >= 20) {
                    val pathUpper = Path()
                    val pathLower = Path()
                    var first = true

                    visibleIndices.forEachIndexed { screenIdx, historyIdx ->
                        if (historyIdx in computedBB.indices) {
                            val bb = computedBB[historyIdx]
                            val x = (screenIdx * stepX) + (stepX / 2f)
                            val yUpper = size.height * (1f - ((bb.upper - chartMin) / (chartMax - chartMin)).toFloat())
                            val yLower = size.height * (1f - ((bb.lower - chartMin) / (chartMax - chartMin)).toFloat())

                            if (first) {
                                pathUpper.moveTo(x, yUpper)
                                pathLower.moveTo(x, yLower)
                                first = false
                            } else {
                                pathUpper.lineTo(x, yUpper)
                                pathLower.lineTo(x, yLower)
                            }
                        }
                    }

                    // Complete closed polygon for BB channel fill shading
                    val comboPath = Path()
                    visibleIndices.forEachIndexed { screenIdx, historyIdx ->
                        if (historyIdx in computedBB.indices) {
                            val bb = computedBB[historyIdx]
                            val x = (screenIdx * stepX) + (stepX / 2f)
                            val yUpper = size.height * (1f - ((bb.upper - chartMin) / (chartMax - chartMin)).toFloat())
                            if (screenIdx == 0) comboPath.moveTo(x, yUpper) else comboPath.lineTo(x, yUpper)
                        }
                    }
                    for (screenIdx in (visibleCandles.size - 1) downTo 0) {
                        val historyIdx = (candles.size - visibleCandles.size) + screenIdx
                        if (historyIdx in computedBB.indices) {
                            val bb = computedBB[historyIdx]
                            val x = (screenIdx * stepX) + (stepX / 2f)
                            val yLower = size.height * (1f - ((bb.lower - chartMin) / (chartMax - chartMin)).toFloat())
                            comboPath.lineTo(x, yLower)
                        }
                    }
                    comboPath.close()

                    drawPath(path = comboPath, color = bbChannelColor)
                    drawPath(path = pathUpper, color = bbOuterColor, style = Stroke(width = 2.5f))
                    drawPath(path = pathLower, color = bbOuterColor, style = Stroke(width = 2.5f))
                }

                // 3. Draw Candlesticks (bodies & shadows)
                visibleCandles.forEachIndexed { i, candle ->
                    val x = (i * stepX) + (stepX / 2f)
                    val candleWidth = stepX * 0.65f

                    // Map open, close, high, low coordinates
                    val yOpen = size.height * (1f - ((candle.open - chartMin) / (chartMax - chartMin)).toFloat())
                    val yClose = size.height * (1f - ((candle.close - chartMin) / (chartMax - chartMin)).toFloat())
                    val yHigh = size.height * (1f - ((candle.high - chartMin) / (chartMax - chartMin)).toFloat())
                    val yLow = size.height * (1f - ((candle.low - chartMin) / (chartMax - chartMin)).toFloat())

                    val isUp = candle.close >= candle.open
                    val color = if (isUp) greenCandleColor else redCandleColor

                    // Wick line (High to Low shadow)
                    drawLine(
                        color = color,
                        start = Offset(x, yHigh),
                        end = Offset(x, yLow),
                        strokeWidth = 3f
                    )

                    // Body rectangle
                    val top = minOf(yOpen, yClose)
                    val bottom = maxOf(yOpen, yClose)
                    val height = maxOf(bottom - top, 3f) // Ensure at least a slip of thickness

                    drawRect(
                        color = color,
                        topLeft = Offset(x - (candleWidth / 2f), top),
                        size = Size(candleWidth, height)
                    )
                }

                // 4. Draw Simple Moving Average Line (SMA)
                if (showSMA) {
                    val path = Path()
                    var first = true
                    visibleIndices.forEachIndexed { screenIdx, historyIdx ->
                        if (historyIdx in computedSma.indices) {
                            val sma = computedSma[historyIdx]
                            val x = (screenIdx * stepX) + (stepX / 2f)
                            val y = size.height * (1f - ((sma - chartMin) / (chartMax - chartMin)).toFloat())

                            if (first) {
                                path.moveTo(x, y)
                                first = false
                            } else {
                                path.lineTo(x, y)
                            }
                        }
                    }
                    drawPath(path = path, color = smaColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                }

                // 5. Draw Exponential Moving Average Line (EMA)
                if (showEMA) {
                    val path = Path()
                    var first = true
                    visibleIndices.forEachIndexed { screenIdx, historyIdx ->
                        if (historyIdx in computedEma.indices) {
                            val ema = computedEma[historyIdx]
                            val x = (screenIdx * stepX) + (stepX / 2f)
                            val y = size.height * (1f - ((ema - chartMin) / (chartMax - chartMin)).toFloat())

                            if (first) {
                                path.moveTo(x, y)
                                first = false
                            } else {
                                path.lineTo(x, y)
                            }
                        }
                    }
                    drawPath(path = path, color = emaColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                }

                // 6. Draw Dashboard Right Side Scale Values (Analytical Prices)
                drawLine(
                    color = DividerColor,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 2f
                )

                // 7. Live horizontal flashing price indicator
                val liveY = size.height * (1f - ((currentPrice - chartMin) / (chartMax - chartMin)).toFloat())
                if (liveY in 0f..size.height) {
                    drawLine(
                        color = XylosPrimary.copy(alpha = 0.8f),
                        start = Offset(0f, liveY),
                        end = Offset(size.width, liveY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )
                }
            }

            // Floated real-time labels on the upper left for technical depth
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "PAIR: $asset",
                    color = TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "RATE: " + if (currentPrice < 10.0) String.format("%.4f", currentPrice) else String.format("%.2f", currentPrice),
                    color = XylosPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                if (showSMA) {
                    val smaLast = computedSma.lastOrNull() ?: 0.0
                    Text(
                        text = "SMA (14): " + if (smaLast < 10.0) String.format("%.4f", smaLast) else String.format("%.2f", smaLast),
                        color = smaColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (showEMA) {
                    val emaLast = computedEma.lastOrNull() ?: 0.0
                    Text(
                        text = "EMA (9):  " + if (emaLast < 10.0) String.format("%.4f", emaLast) else String.format("%.2f", emaLast),
                        color = emaColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // RSI analytic panel
        if (showRSI) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left label
                Column(
                    modifier = Modifier
                        .width(44.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("RSI", color = TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    val rsiLast = computedRsi.lastOrNull() ?: 50.0
                    Text(
                        text = String.format("%.1f", rsiLast),
                        color = rsiLineColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // RSI sub-canvas chart
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .background(XylosBackground, RoundedCornerShape(8.dp))
                        .border(1.dp, DividerColor, RoundedCornerShape(8.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stepX = size.width / visibleCandles.size

                        // Draw lines for overbought (70) and oversold (30) levels
                        val y70 = size.height * 0.3f
                        val y30 = size.height * 0.7f
                        
                        drawLine(
                            color = DividerColor,
                            start = Offset(0f, y70),
                            end = Offset(size.width, y70),
                            strokeWidth = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                        drawLine(
                            color = DividerColor,
                            start = Offset(0f, y30),
                            end = Offset(size.width, y30),
                            strokeWidth = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )

                        // Draw golden mid-line (50)
                        drawLine(
                            color = DividerColor.copy(alpha = 0.3f),
                            start = Offset(0f, size.height * 0.5f),
                            end = Offset(size.width, size.height * 0.5f),
                            strokeWidth = 0.8f
                        )

                        // Plot RSI line path
                        val rsiPath = Path()
                        var first = true
                        visibleIndices.forEachIndexed { screenIdx, historyIdx ->
                            if (historyIdx in computedRsi.indices) {
                                val rsi = computedRsi[historyIdx]
                                val x = (screenIdx * stepX) + (stepX / 2f)
                                // RSI runs from 0 to 100
                                val y = size.height * (1f - (rsi / 100f).toFloat())

                                if (first) {
                                    rsiPath.moveTo(x, y)
                                    first = false
                                } else {
                                    rsiPath.lineTo(x, y)
                                }
                            }
                        }
                        drawPath(path = rsiPath, color = rsiLineColor, style = Stroke(width = 3.5f))
                    }
                }
            }
        }
    }
}

// --- Analytic Helper Calculations ---

fun calculateSMA(candles: List<Candle>, index: Int, period: Int): Double {
    if (index < period - 1 || index >= candles.size) {
        return candles.getOrNull(index)?.close ?: 0.0
    }
    var sum = 0.0
    for (i in (index - period + 1)..index) {
        sum += candles[i].close
    }
    return sum / period
}

fun calculateEMA(candles: List<Candle>, index: Int, period: Int): Double {
    if (index >= candles.size) return 0.0
    if (index < period - 1) return candles[index].close

    val k = 2.0 / (period + 1.0)
    var ema = calculateSMA(candles, period - 1, period)
    for (i in period..index) {
        ema = (candles[i].close * k) + (ema * (1.0 - k))
    }
    return ema
}

fun calculateBollingerBands(candles: List<Candle>, index: Int, period: Int, multiplier: Double): BollingerBandsState {
    val defaultVal = candles.getOrNull(index)?.close ?: 0.0
    if (index < period - 1 || index >= candles.size) {
        return BollingerBandsState(defaultVal, defaultVal, defaultVal)
    }
    val sma = calculateSMA(candles, index, period)
    var sumSqDiff = 0.0
    for (i in (index - period + 1)..index) {
        sumSqDiff += Math.pow(candles[i].close - sma, 2.0)
    }
    val stdDev = sqrt(sumSqDiff / period)
    return BollingerBandsState(
        upper = sma + (multiplier * stdDev),
        middle = sma,
        lower = sma - (multiplier * stdDev)
    )
}

fun calculateRSI(candles: List<Candle>, index: Int, period: Int): Double {
    if (index < period || index >= candles.size) return 50.0

    var gains = 0.0
    var losses = 0.0
    for (i in (index - period + 1)..index) {
        val diff = candles[i].close - candles[i - 1].close
        if (diff > 0) gains += diff else losses += -diff
    }

    if (losses == 0.0) return 100.0
    val rs = gains / losses
    return 100.0 - (100.0 / (1.0 + rs))
}
