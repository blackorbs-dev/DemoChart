package blackorbs.dev.demochart.trading

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class OptionWindow(val type: String, val strike: Float)

@Composable
fun OptionChartPlaceholder(
    modifier: Modifier = Modifier,
    window: OptionWindow,
    onClose: () -> Unit
) {
    Column(
        modifier = modifier
            .padding(top = 10.dp)
            .background(Color(0xFF151515))
            .fillMaxSize()
    ) {
        HorizontalDivider(
            color = Color(0xFF424242),
        )
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${window.type} • ${window.strike.toInt()}",
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(onClick = onClose) {
                Text("Close", color = Color(0xFFBDBDBD))
            }
        }

        // Stats row
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("LTP: 53.75", color = Color(0xFF00C853))
            Text("Vol: 12.3K", color = Color.Gray)
            Text("OI: 8.5K", color = Color.Gray)
        }

        Spacer(Modifier.height(12.dp))

        // Fake mini chart area
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(12.dp)
                .background(Color(0xFF121212), RoundedCornerShape(8.dp))
        ) {
            val sparkData = remember { generatePremiumData() }

            Sparkline(
                values = sparkData,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            )
        }
    }
}
fun generatePremiumData(): List<Float> {
    val start = (40..80).random().toFloat()
    return List(25) {
        start + (-10..10).random()
    }
}

@Composable
fun Sparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = Color(0xFF2F6BFF)
) {
    Canvas(modifier = modifier) {

        if (values.size < 2) return@Canvas

        val max = values.max()
        val min = values.min()
        val range = (max - min).takeIf { it != 0f } ?: 1f

        val stepX = size.width / (values.size - 1)

        val path = Path()

        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v - min) / range) * size.height

            if (i == 0) path.moveTo(x, y)
            else path.lineTo(x, y)
        }

        // Draw line
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx())
        )

        // Fill below line
        val fillPath = path.apply {
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.35f), Color.Transparent)
            )
        )
    }
}
