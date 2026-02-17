@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package blackorbs.dev.demochart.trading

import android.graphics.*
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.round
import info.appdev.charting.charts.CandleStickChart
import info.appdev.charting.components.XAxis
import info.appdev.charting.components.YAxis
import info.appdev.charting.data.CandleData
import info.appdev.charting.data.CandleDataSet
import info.appdev.charting.data.CandleEntry
import info.appdev.charting.renderer.CandleStickChartRenderer
import info.appdev.charting.utils.Transformer
import info.appdev.charting.utils.ViewPortHandler
import info.appdev.charting.animation.ChartAnimator
import info.appdev.charting.components.AxisBase
import info.appdev.charting.formatter.IAxisValueFormatter
import info.appdev.charting.renderer.YAxisRenderer
import kotlinx.coroutines.isActive
import kotlin.math.abs
val bg = Color(0xFF000000)
val pillBg = Color(0xFF141414)
val grid = Color(0xFF2A2A2A)
val axisText = Color(0xFFD5D4D4)
val green = Color(0xFF00C853)
val red = Color(0xFFE53935)
val blue = Color(0xFF2F6BFF)
val white = Color(0xFFFFFFFF)

@Composable
fun TradingChartScreenAndroidChart(
    modifier: Modifier = Modifier,
) {
    var strike by remember { mutableStateOf<Float?>(null) }
    var spot by remember { mutableStateOf<Float?>(null) }

    var cePrice by remember { mutableFloatStateOf(112.5f) }
    var pePrice by remember { mutableFloatStateOf(53.75f) }

    LaunchedEffect(strike, spot) {
        // If no strike selected yet, don’t tick
        val selectedStrike = strike ?: return@LaunchedEffect

        while (isActive) {
            kotlinx.coroutines.delay(700)

            val spot = (spot ?: 71636.5f) // replace with last close if you have it
            val (ce, pe) = computePremiums(spot, selectedStrike, cePrice, pePrice)

            cePrice = ce
            pePrice = pe
        }
    }

    var optionWindow by remember { mutableStateOf<OptionWindow?>(null) }

    Scaffold(
        containerColor = Color.Black,
        bottomBar = { BottomSheetTabsCollapsed() }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(top = 16.dp)
                .background(Color.Black)
        ) {

            if (optionWindow == null) {
                // Single chart view
                // ---- Top “symbol pill” ----
                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        .background(pillBg, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "BTCUSD • BINANCE • Perp Futures",
                                color = white,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("O ", color = axisText, fontSize = 13.sp)
                            Text("22308.55", color = green, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(12.dp))
                            Text("H ", color = axisText, fontSize = 13.sp)
                            Text("22308.30", color = green, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(12.dp))
                            Text("L ", color = axisText, fontSize = 13.sp)
                            Text("22298.95", color = green, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(12.dp))
                            Text("C ", color = axisText, fontSize = 13.sp)
                            Text("22303.10", color = green, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                ChartHost(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    strike = strike,
                    yVal = spot,
                    cePrice = cePrice,
                    pePrice = pePrice,
                    onAddStrike = { raw ->
                        spot = raw
                        strike = roundToNearest50(raw)
                    },
                    onOpenOption = { type, s ->
                        optionWindow = OptionWindow(type = type, strike = s)
                    }
                )
            } else {
                // Split view: underlying chart + option chart (placeholder)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    ChartHost(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        strike = strike,
                        yVal = spot,
                        cePrice = cePrice,
                        pePrice = pePrice,
                        onAddStrike = { raw ->
                            spot = raw
                            strike = roundToNearest50(raw)
                        },
                        onOpenOption = { type, s -> optionWindow = OptionWindow(type, s) }
                    )

                    OptionChartPlaceholder(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        window = optionWindow!!,
                        onClose = { optionWindow = null }
                    )
                }
            }
        }
    }
}

private fun computePremiums(
    spot: Float,
    strike: Float,
    prevCe: Float,
    prevPe: Float
): Pair<Float, Float> {
    val intrinsicCe = kotlin.math.max(spot - strike, 0f)
    val intrinsicPe = kotlin.math.max(strike - spot, 0f)

    // "time value" (bigger when near-the-money)
    val moneyness = kotlin.math.abs(spot - strike)
    val timeValue = (35f - (moneyness / 8f)).coerceIn(8f, 35f)

    // small random market noise
    fun noise() = ((-20..20).random() / 10f) // -2.0 .. +2.0

    // target premiums
    val targetCe = intrinsicCe + timeValue + noise()
    val targetPe = intrinsicPe + timeValue + noise()

    // smooth movement (so it "ticks" not jumps)
    fun smooth(prev: Float, target: Float): Float {
        val alpha = 0.25f
        return prev + (target - prev) * alpha
    }

    val ce = smooth(prevCe, targetCe).coerceAtLeast(0.5f)
    val pe = smooth(prevPe, targetPe).coerceAtLeast(0.5f)

    return ce to pe
}

// -------------------- Chart Host --------------------

@Composable
private fun ChartHost(
    modifier: Modifier,
    strike: Float?,
    yVal: Float?,
    cePrice: Float,
    pePrice: Float,
    onAddStrike: (Float) -> Unit,
    onOpenOption: (type: String, strike: Float) -> Unit,
) {
    val density = LocalDensity.current
    AndroidView(
        modifier = modifier,
        factory = { context ->
            CandleStickChart(context).apply {
                setupBaseStyle()

                // Demo candles (replace with real)
                data = buildDemoCandleData()

                // X domain to allow tick at 26 even if your last candle is at 20
                xAxis.axisMinimum = -1f
                xAxis.axisMaximum = 28f

                // Install renderer that draws strike line + chips
                renderer = OptionOverlayRenderer(this, animator, viewPortHandler).also {
                    it.onChipTap = onOpenOption
                }

                val strikeAxisRenderer = StrikeYAxisRenderer(
                    viewPortHandler,
                    axisRight,
                    getTransformer(YAxis.AxisDependency.RIGHT)
                )

                rendererRightYAxis = strikeAxisRenderer


                // Touch handling:
                setOnTouchListener { v, ev ->
                    if (ev.action != MotionEvent.ACTION_UP) return@setOnTouchListener false

                    val r = renderer as OptionOverlayRenderer

                    // 1) CE/PE chip tap
                    r.hitTest(ev.x, ev.y)?.let { (type, s) ->
                        onOpenOption(type, s)
                        v.performClick()
                        invalidate()
                        return@setOnTouchListener true
                    }

                    // 2) right axis tap -> snap -> set strike
                    if (isTapOnRightAxis(ev.x)) {
                        val raw = yValueFromTouch(ev.y)
                        onAddStrike(raw)
                        v.performClick()
                        invalidate()
                        return@setOnTouchListener true
                    }

                    false
                }
            }
        },
        update = { chart ->
            // Update overlay state into renderer
            val r = chart.renderer as OptionOverlayRenderer
            r.strike = strike
            r.tapValue = yVal
            r.cePrice = cePrice
            r.pePrice = pePrice

            val ry = chart.rendererRightYAxis as StrikeYAxisRenderer
            ry.strike = strike
            chart.invalidate()
        }
    )
}

// -------------------- Base Style --------------------

private fun CandleStickChart.setupBaseStyle() {
    setBackgroundColor(android.graphics.Color.BLACK)
    setDrawBorders(false)
    description.isEnabled = false
    legend.isEnabled = false

    setTouchEnabled(true)
    isDragEnabled = true
    setScaleEnabled(true)
    isPinchZoom = true

    // X axis
    xAxis.apply {
        position = XAxis.XAxisPosition.BOTTOM
        isDrawAxisLine = false
        isDrawGridLines = true
        gridColor = grid.toArgb()
        textColor = axisText.toArgb()
        textSize = 14f
        enableGridDashedLine(10f, 10f,0f)
        valueFormatter = object : IAxisValueFormatter {
            override fun getFormattedValue(value: Float, axis: AxisBase?): String {
                val x = value.toInt()
                // Your rule: spacing=7, offset=5 => ticks 5,12,19,26
                return when (x) {
                    5 -> "10:00"
                    10 -> "11:00"
                    15 -> "12:00"
                    20 -> "13:00"
                    else -> ""
                }
            }
        }
    }

    // Right axis only
    axisLeft.isEnabled = false
    axisRight.apply {
        isDrawAxisLine = false
        isDrawGridLines = true
        Color(0xFF363636)
        gridColor = grid.toArgb()
        textColor = axisText.toArgb()
        textSize = 14f
        enableGridDashedLine(10f, 10f,0f)

        // Y range like screenshot
        axisMinimum = 71250f
        axisMaximum = 71850f

        // Grid spacing 50
        granularity = 50f
        isGranularity = true
        setLabelCount(((axisMaximum - axisMinimum) / 50f).toInt() + 1, true)

        valueFormatter = object : IAxisValueFormatter {
            override fun getFormattedValue(value: Float,axis: AxisBase?): String = value.toInt().toString()
        }
    }
}

// -------------------- Tap helpers --------------------

private fun CandleStickChart.isTapOnRightAxis(x: Float): Boolean =
    x >= viewPortHandler.contentRight()

private fun CandleStickChart.yValueFromTouch(yPx: Float): Float {
    val p = getValuesByTouchPoint(
        viewPortHandler.contentRight(),
        yPx,
        YAxis.AxisDependency.RIGHT
    )
    return p.y.toFloat()
}

private fun roundToNearest50(value: Float): Float =
    round(value / 50f) * 50f

// -------------------- Renderer: strike line + CE/PE blocks --------------------

private class OptionOverlayRenderer(
    private val chart: CandleStickChart,
    animator: ChartAnimator,
    viewPortHandler: ViewPortHandler,
) : CandleStickChartRenderer(chart, animator, viewPortHandler) {

    // single strike (change to list if you want many)
    var strike: Float? = null
    var tapValue: Float? = null
    var cePrice: Float = 0f
    var pePrice: Float = 0f

    var onChipTap: ((type: String, strike: Float) -> Unit)? = null

    private val blueLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0B4FF5.toInt()
        strokeWidth = dp(1.4f)
    }

    private var ceRect: RectF? = null
    private var peRect: RectF? = null
    private var activeStrikeForRects: Float? = null

    override fun drawExtras(canvas: Canvas) {
        super.drawExtras(canvas)

        val s = strike ?: run {
            ceRect = null
            peRect = null
            activeStrikeForRects = null
            return
        }

        // If strike is out of visible range, don't draw
        if (s < chart.axisRight.axisMinimum || s > chart.axisRight.axisMaximum) return

        val y = yPxForValue(s)

        val left = chart.viewPortHandler.contentLeft()
        val right = chart.viewPortHandler.contentRight()
        // 3) Draw Y-axis green label bubble in right gutter
        tapValue?.let { raw ->
            val yRaw = yPxForValue(raw)
            drawYLabel(canvas, yRaw, raw)
        }
        // horizontal strike line
        canvas.drawLine(left, y, right-dp(12f), y, blueLine)

        // CE/PE chips in axis area (outside plot)
        val chipLeft = left + dp(22f)
        val chipH = dp(24f)
        val chipW = dp(84f)
        val gap = dp(30f)
        val radius = dp(4f)

        val ce = RectF(chipLeft, y - chipH / 2, chipLeft + chipW, y + chipH / 2)
        val pe = RectF(ce.right + gap, y - chipH / 2, ce.right + gap + chipW, y + chipH / 2)

        drawChip(canvas, ce, "CE", cePrice, radius)
        drawChip(canvas, pe, "PE", pePrice, radius)

        ceRect = ce
        peRect = pe
        activeStrikeForRects = s
    }
    private val chipOuterStrokeWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }

    private val chipLeftFillWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.FILL
    }

    private val chipRightFillBlack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF000000.toInt()
        style = Paint.Style.FILL
    }

    private val chipLeftTextBlack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF000000.toInt()
        textSize = 36f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }

//    @RequiresApi(Build.VERSION_CODES.Q)
    private val chipRightTextWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = axisText.toArgb()
        textSize = 36f
//        wordSpacing = -4f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
    }

    private fun drawChip(c: Canvas, r: RectF, kind: String, price: Float, radius: Float) {
        val mid = r.left + r.width() * 0.3f // left segment width (tweak 0.38–0.48)
        val outerPath = Path().apply { addRoundRect(r, radius, radius, Path.Direction.CW) }
        c.save()
        c.clipPath(outerPath)
        // Right fill (black) full rect first
        c.drawRect(r, chipRightFillBlack)
        // Left fill (white) on top, only left portion
        c.drawRect(RectF(r.left, r.top, mid, r.bottom), chipLeftFillWhite)
        c.restore()
        // White outer border
        c.drawRoundRect(r, radius, radius, chipOuterStrokeWhite)
        // Text vertical centering
        fun baselineCenter(p: Paint): Float {
            val fm = p.fontMetrics
            return r.centerY() - (fm.ascent + fm.descent) / 2f
        }
        val kindBaseline = baselineCenter(chipLeftTextBlack)
        val priceBaseline = baselineCenter(chipRightTextWhite)
        // Padding
        val pad = dp(4f)
        // Left text ("CE"/"PE") — left aligned, inside white segment
        c.drawText(kind, r.left + pad, kindBaseline, chipLeftTextBlack)
        // Right text (price) — right aligned, inside black segment
        val priceText = "$ ${formatPrice(price)}" // no "$" unless you really want it
        c.drawText(priceText, r.right - pad*1.8f, priceBaseline, chipRightTextWhite)
    }

    private val yLabelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2ECC71.toInt()
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)

        pathEffect = DashPathEffect(
            floatArrayOf(8f, 8f), // dash length, gap length
            0f
        )
    }
    private val yLabelText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2ECC71.toInt()
        textSize = dp(13f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.LEFT
    }
    private fun drawYLabel(canvas: Canvas, yPx: Float, value: Float) {
        val vp = chart.viewPortHandler

        val text = formatPrice(value)
        val padY = dp(6f)

        val fm = yLabelText.fontMetrics
        val textH = fm.descent - fm.ascent

        val boxH = textH + padY * 2

        val left = vp.contentLeft()
        val right = vp.contentRight()
        val top = yPx - boxH / 2f

        val textY = top + padY - fm.ascent
        canvas.drawLine(left, yPx, right-padY, yPx, yLabelFill)
        canvas.drawText(text, right-10f, textY, yLabelText)
    }


    fun hitTest(x: Float, y: Float): Pair<String, Float>? {
        val s = activeStrikeForRects ?: return null
        val ce = ceRect
        if (ce != null && ce.contains(x, y)) return "CE" to s
        val pe = peRect
        if (pe != null && pe.contains(x, y)) return "PE" to s
        return null
    }

    private fun yPxForValue(value: Float): Float {
        val transformer: Transformer = chart.getTransformer(YAxis.AxisDependency.RIGHT)
        val pts = floatArrayOf(0f, value)
        transformer.pointValuesToPixel(pts)
        return pts[1]
    }

    private fun dp(dp: Float): Float = dp * chart.context.resources.displayMetrics.density

    private fun formatPrice(v: Float): String {
        // keep it short like screenshot
        return if (v >= 100f) String.format("%.1f", v) else String.format("%.2f", v)
    }
}

private class StrikeYAxisRenderer(
    viewPortHandler: ViewPortHandler,
    axis: YAxis,
    trans: Transformer,
) : YAxisRenderer(viewPortHandler, axis, trans) {

    var strike: Float? = null

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0B4FF5.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    override fun renderAxisLabels(canvas: Canvas) {
        // 1) draw axis labels exactly once
        super.renderAxisLabels(canvas)

        // 2) overlay border around strike label
        val s = strike ?: return

        // Convert strike -> pixel Y
        val pts = floatArrayOf(0f, s)
        transformer?.pointValuesToPixel(pts)
        val strikeY = pts[1]

        if (strikeY < viewPortHandler.contentTop() || strikeY > viewPortHandler.contentBottom()) return

        val entries = axis.entries
        var best = -1
        var bestDist = Float.MAX_VALUE

        for (i in entries.indices) {
            val p = floatArrayOf(0f, entries[i])
            transformer?.pointValuesToPixel(p)
            val y = p[1]
            val d = abs(y - strikeY)
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }

        if (best == -1 || bestDist > 6f) return

        val text = axis.getFormattedLabel(best)
        val paint = paintAxisLabels

        val textW = paint.measureText(text)
        val fm = paint.fontMetrics

        val padX = 18f
        val padY = 20f
        val radius = 10f
        val x = viewPortHandler.contentRight() - padX * 2 + 4f
        val y = strikeY + fm.descent / 2f
        val top = y + fm.ascent - padY + 12f
        val right = x + textW + padX * 2 + 6f
        val bottom = y + fm.descent + padY - 2f
        canvas.drawRoundRect(RectF(x, top, right, bottom), radius, radius, borderPaint)
    }
}



// -------------------- Demo candle data --------------------

private fun buildDemoCandleData(): CandleData {
    // 21 points (0..20), shaped like screenshot and within 71250..71850
    val o = listOf(
        71620f, 71640f, 71605f, 71670f, 71610f,
        71550f, 71600f, 71635f, 71615f, 71730f,
        71600f, 71560f, 71510f, 71545f, 71505f,
        71530f, 71600f, 71655f, 71620f, 71635f,
        71625f
    )

    val h = listOf(
        71680f, 71690f, 71650f, 71710f, 71640f,
        71620f, 71650f, 71680f, 71670f, 71780f,
        71650f, 71600f, 71560f, 71575f, 71550f,
        71580f, 71640f, 71710f, 71670f, 71680f,
        71660f
    )

    val l = listOf(
        71580f, 71600f, 71570f, 71610f, 71540f,
        71500f, 71560f, 71590f, 71580f, 71620f,
        71540f, 71510f, 71495f, 71500f, 71490f,
        71510f, 71570f, 71610f, 71590f, 71600f,
        71605f
    )

    val c = listOf(
        71640f, 71605f, 71670f, 71610f, 71550f,
        71600f, 71635f, 71615f, 71730f, 71600f,
        71560f, 71510f, 71545f, 71505f, 71530f,
        71600f, 71655f, 71620f, 71635f, 71625f,
        71636.5f
    )

    val entries = o.indices.map { i ->
        CandleEntry(i.toFloat(), h[i], l[i], o[i], c[i])
    }

    val set = CandleDataSet(entries.toMutableList(), "").apply {
        axisDependency = YAxis.AxisDependency.RIGHT
        isDrawValues = false
        shadowColorSameAsCandle = true
        shadowWidth = 1f
        isHighlight = false
        barSpace = 0.2f

        increasingColor = 0xFF00C853.toInt()
        decreasingColor = 0xFFE53935.toInt()
        neutralColor = 0xFF00C853.toInt()
        increasingPaintStyle = Paint.Style.FILL
        decreasingPaintStyle = Paint.Style.FILL
    }

    return CandleData(set)
}

// -------------------- Bottom tabs (UI only) --------------------

@Composable
fun BottomSheetTabsCollapsed(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp),
        color = Color(0xFF252424),
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp)
        ) {
            // Drag handle
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 42.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF5B5959).copy(alpha = 0.6f))
            )

            Spacer(Modifier.height(10.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Orders (0)", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("Positions (0)", color = Color(0xFFBDBDBD))
                Text("History (0)", color = Color(0xFFBDBDBD))
            }
        }
    }
}
