package com.despesas.gestor.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.despesas.gestor.ui.theme.SignatureGradient

/**
 * Barra inferior "flutuante" (telemóvel): separadores à volta de um botão
 * central destacado para fotografar uma fatura — o gesto mais frequente.
 */
@Composable
fun AppBottomBar(
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    onCapture: () -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().shadow(12.dp, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                BarItem(BottomTab.HOME, selectedRoute, onSelect, Modifier.weight(1f))
                BarItem(BottomTab.WEEKLY, selectedRoute, onSelect, Modifier.weight(1f))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    CaptureButton(onCapture)
                }
                BarItem(BottomTab.FIXED, selectedRoute, onSelect, Modifier.weight(1f))
                BarItem(BottomTab.SHOPPING, selectedRoute, onSelect, Modifier.weight(1f))
            }
        }
    }
}

/**
 * Barra lateral para ecrãs largos (PC, tablet): marca da app, botão de
 * fatura e separadores em coluna.
 */
@Composable
fun AppSideRail(
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    onCapture: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxHeight().width(108.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxHeight().padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "€",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.tertiary
            )
            Text("Despesas", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(28.dp))
            CaptureButton(onCapture)
            Spacer(Modifier.height(28.dp))
            BottomTab.entries.forEach { tab ->
                BarItem(tab, selectedRoute, onSelect, Modifier.fillMaxWidth().padding(vertical = 6.dp))
            }
        }
    }
}

@Composable
private fun BarItem(
    tab: BottomTab,
    selectedRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = selectedRoute == tab.route
    val color = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onSelect(tab.route) }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Indicador em "pílula" atrás do ícone selecionado.
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else androidx.compose.ui.graphics.Color.Transparent
                )
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Icon(tab.icon, contentDescription = tab.label, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(
            tab.label,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}

@Composable
private fun CaptureButton(onCapture: () -> Unit) {
    Box(
        Modifier
            .size(54.dp)
            .shadow(8.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(SignatureGradient)
            .clickable { onCapture() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Outlined.PhotoCamera,
            contentDescription = "Nova fatura",
            tint = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}
