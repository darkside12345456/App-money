package com.despesas.gestor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.despesas.gestor.util.Money

/** Um valor para o gráfico de barras de comparação mensal. */
data class BarValue(val label: String, val value: Double)

/**
 * Gráfico de barras verticais simples, desenhado só com composables (sem
 * bibliotecas externas). Usado para comparar o gasto total entre meses.
 */
@Composable
fun MonthlyBarChart(
    values: List<BarValue>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary
) {
    if (values.isEmpty()) return
    val max = (values.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1.0)
    Row(
        modifier = modifier.fillMaxWidth().height(160.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEach { bar ->
            val fraction = (bar.value / max).toFloat().coerceIn(0.02f, 1f)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    Money.format(bar.value),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 4.dp)
                        .height((110 * fraction).dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(barColor)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    bar.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Um segmento da barra de repartição por categoria. */
data class Segment(val label: String, val value: Double, val color: Color)

/**
 * Barra horizontal empilhada que mostra a repartição do gasto por categoria.
 */
@Composable
fun StackedCategoryBar(
    segments: List<Segment>,
    modifier: Modifier = Modifier
) {
    val total = segments.sumOf { it.value }
    if (total <= 0.0) return
    // Segmentos separados por um pequeno espaço, cada um com cantos redondos.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        segments.forEach { seg ->
            val weight = (seg.value / total).toFloat().coerceAtLeast(0.02f)
            Box(
                Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(seg.color)
            )
        }
    }
}

/**
 * Gráfico de 7 barras (segunda a domingo). Hoje fica a pêssego, o dia
 * selecionado a ameixa forte; toca numa barra para a selecionar.
 */
@Composable
fun WeekBars(
    totals: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    todayIndex: Int? = null,
    selectedIndex: Int? = null,
    barAreaHeight: Int = 120,
    showValues: Boolean = true,
    onSelect: ((Int) -> Unit)? = null
) {
    val max = (totals.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val muted = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        totals.forEachIndexed { i, value ->
            val color = when {
                i == selectedIndex -> primary
                i == todayIndex -> accent
                else -> muted
            }
            val fraction = (value / max).toFloat()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .then(if (onSelect != null) Modifier.clickable { onSelect(i) } else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (showValues) {
                    Text(
                        if (value > 0) compactEuros(value) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Box(
                    Modifier.fillMaxWidth().height(barAreaHeight.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.72f)
                            .fillMaxHeight(if (value > 0) fraction.coerceIn(0.06f, 1f) else 0.04f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (value > 0) color else MaterialTheme.colorScheme.outlineVariant)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    labels.getOrElse(i) { "" },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (i == todayIndex || i == selectedIndex) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Valor curto para etiquetas de gráfico: "8€", "12,5€", "1,2k€". */
fun compactEuros(value: Double): String = when {
    value >= 1000 -> String.format(java.util.Locale("pt", "PT"), "%.1fk€", value / 1000)
    value >= 100 || value % 1.0 == 0.0 -> "${value.toInt()}€"
    else -> String.format(java.util.Locale("pt", "PT"), "%.1f€", value)
}
