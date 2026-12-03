package ua.ahunenelovit.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.ahunenelovit.app.network.NetworkMonitor
import ua.ahunenelovit.app.network.NetworkSnapshot
import ua.ahunenelovit.app.network.SignalQuality
import ua.ahunenelovit.app.network.SystemShortcuts

@Composable
fun AhunenelovitScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val monitor = remember { NetworkMonitor(context) }
    var snapshot by remember { mutableStateOf(NetworkSnapshot()) }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = monitor.readSnapshot()
            delay(3000)
        }
    }

    val qualityColor = when (snapshot.quality) {
        SignalQuality.EXCELLENT -> Color(0xFF4ADE80)
        SignalQuality.GOOD -> Color(0xFF38BDF8)
        SignalQuality.FAIR -> Color(0xFFFACC15)
        SignalQuality.POOR -> Color(0xFFF87171)
        SignalQuality.NONE -> Color(0xFF94A3B8)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Ахуненеловит",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Мониторинг и форсирование 4G LTE",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            IconButton(onClick = { scope.launch { snapshot = monitor.readSnapshot() } }) {
                Icon(Icons.Default.Refresh, contentDescription = "Обновить")
            }
        }

        // Главная кнопка: открыть скрытое меню RadioInfo (Только LTE)
        Button(
            onClick = {
                val opened = SystemShortcuts.openRadioInfo(context)
                if (!opened) {
                    Toast.makeText(
                        context,
                        "Не удалось открыть RadioInfo на этой прошивке",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.SettingsInputAntenna, contentDescription = null)
            Spacer(Modifier.padding(4.dp))
            Text("Открыть инженерное меню (Только LTE)")
        }

        // Предупреждение и кнопка перезапуска интернета
        if (snapshot.needsRestartHint) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.padding(4.dp))
                        Text(
                            text = "Связь нестабильна или нет 4G",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Попробуйте передёрнуть мобильный интернет или режим полёта.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { SystemShortcuts.openInternetPanelOrAirplane(context) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("Перезапустить инет")
                        }
                        OutlinedButton(
                            onClick = { SystemShortcuts.openMobileNetworkSettings(context) }
                        ) {
                            Text("Настройки сети")
                        }
                    }
                }
            }
        }

        // Карточка статуса сети
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.SignalCellularAlt,
                            contentDescription = null,
                            tint = qualityColor
                        )
                        Spacer(Modifier.padding(4.dp))
                        Text(
                            text = "${snapshot.operatorName} • ${snapshot.networkType}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = snapshot.quality.label,
                        color = qualityColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                MetricRow("Интернет", if (snapshot.hasValidatedInternet) "Работает" else "Нет доступа")
                MetricRow("Пинг (1.1.1.1)", snapshot.pingMs?.let { "$it мс" } ?: "—")
                MetricRow(
                    "Сигнал",
                    listOfNotNull(
                        snapshot.dbm?.let { "$it dBm" },
                        snapshot.asu?.let { "$it asu" }
                    ).joinToString(" / ").ifEmpty { "—" }
                )
                MetricRow("Роуминг", if (snapshot.isRoaming) "Да" else "Нет")
            }
        }

        // Карточка технических параметров LTE
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Параметры вышки LTE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                MetricRow("RSRP", snapshot.rsrp?.let { "$it dBm" } ?: "—")
                MetricRow("RSRQ", snapshot.rsrq?.let { "$it dB" } ?: "—")
                MetricRow("SINR", snapshot.sinr?.let { "$it dB" } ?: "—")
                MetricRow("EARFCN (канал)", snapshot.earfcn?.toString() ?: "—")
                MetricRow("Cell ID", snapshot.cellId?.toString() ?: "—")
                MetricRow(
                    "Канал (DL / UL)",
                    if (snapshot.downlinkKbps != null && snapshot.uplinkKbps != null) {
                        "${snapshot.downlinkKbps} / ${snapshot.uplinkKbps} кбит/с"
                    } else {
                        "—"
                    }
                )
            }
        }

        if (snapshot.missingPermissions) {
            Text(
                text = "Для отображения RSRP/RSRQ и Cell ID выдайте разрешения на телефон и геолокацию.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun PlaceholderModuleScreen(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    }
}
