package ua.ahunenelovit.app.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.CellIdentityLte
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

enum class SignalQuality(val label: String) {
    EXCELLENT("Отличный"),
    GOOD("Хороший"),
    FAIR("Средний"),
    POOR("Слабый"),
    NONE("Нет сигнала")
}

data class NetworkSnapshot(
    val operatorName: String = "Неизвестно",
    val networkType: String = "Нет сети",
    val isLteOrBetter: Boolean = false,
    val isRoaming: Boolean = false,
    val dbm: Int? = null,
    val asu: Int? = null,
    val rsrp: Int? = null,
    val rsrq: Int? = null,
    val sinr: Int? = null,
    val earfcn: Int? = null,
    val cellId: Int? = null,
    val downlinkKbps: Int? = null,
    val uplinkKbps: Int? = null,
    val hasValidatedInternet: Boolean = false,
    val pingMs: Long? = null,
    val quality: SignalQuality = SignalQuality.NONE,
    val needsRestartHint: Boolean = false,
    val missingPermissions: Boolean = false
)

class NetworkMonitor(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    @SuppressLint("MissingPermission")
    suspend fun readSnapshot(): NetworkSnapshot = withContext(Dispatchers.IO) {
        val hasPhonePerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val hasLocationPerm = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

        val operator = telephonyManager.networkOperatorName?.takeIf { it.isNotBlank() } ?: "Неизвестно"
        val isRoaming = telephonyManager.isNetworkRoaming

        val dataTypeInt = if (hasPhonePerm) {
            try {
                telephonyManager.dataNetworkType
            } catch (_: SecurityException) {
                TelephonyManager.NETWORK_TYPE_UNKNOWN
            }
        } else {
            TelephonyManager.NETWORK_TYPE_UNKNOWN
        }

        val networkType = mapNetworkType(dataTypeInt)
        val isLteOrBetter = dataTypeInt == TelephonyManager.NETWORK_TYPE_LTE ||
            dataTypeInt == TelephonyManager.NETWORK_TYPE_NR

        var dbm: Int? = null
        var asu: Int? = null
        var rsrp: Int? = null
        var rsrq: Int? = null
        var sinr: Int? = null
        var earfcn: Int? = null
        var cellId: Int? = null

        if (hasLocationPerm) {
            try {
                val cells = telephonyManager.allCellInfo.orEmpty()
                val lteCell = cells.filterIsInstance<CellInfoLte>().firstOrNull { it.isRegistered }
                if (lteCell != null) {
                    val sig: CellSignalStrengthLte = lteCell.cellSignalStrength
                    val id: CellIdentityLte = lteCell.cellIdentity
                    dbm = sig.dbm.takeIf { it != Int.MAX_VALUE }
                    asu = sig.asuLevel.takeIf { it != Int.MAX_VALUE }
                    rsrp = sig.rsrp.takeIf { it != Int.MAX_VALUE }
                    rsrq = sig.rsrq.takeIf { it != Int.MAX_VALUE }
                    sinr = sig.rssnr.takeIf { it != Int.MAX_VALUE }
                    earfcn = id.earfcn.takeIf { it != Int.MAX_VALUE }
                    cellId = id.ci.takeIf { it != Int.MAX_VALUE }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val nrCell = cells.filterIsInstance<CellInfoNr>().firstOrNull { it.isRegistered }
                    val sig = nrCell?.cellSignalStrength as? CellSignalStrengthNr
                    if (sig != null) {
                        dbm = sig.dbm.takeIf { it != Int.MAX_VALUE }
                        asu = sig.asuLevel.takeIf { it != Int.MAX_VALUE }
                    }
                }
            } catch (_: SecurityException) {
                // Игнорируем, если система отозвала разрешение
            }
        }

        val activeNetwork = connectivityManager.activeNetwork
        val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val hasValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val dlKbps = caps?.linkDownstreamBandwidthKbps?.takeIf { it > 0 }
        val ulKbps = caps?.linkUpstreamBandwidthKbps?.takeIf { it > 0 }

        val pingMs = measureTcpPing()
        val quality = classifyQuality(rsrp ?: dbm)

        val needsRestartHint = (!hasValidated && pingMs == null) ||
            (!isLteOrBetter && dataTypeInt != TelephonyManager.NETWORK_TYPE_UNKNOWN) ||
            quality == SignalQuality.POOR

        NetworkSnapshot(
            operatorName = operator,
            networkType = networkType,
            isLteOrBetter = isLteOrBetter,
            isRoaming = isRoaming,
            dbm = dbm,
            asu = asu,
            rsrp = rsrp,
            rsrq = rsrq,
            sinr = sinr,
            earfcn = earfcn,
            cellId = cellId,
            downlinkKbps = dlKbps,
            uplinkKbps = ulKbps,
            hasValidatedInternet = hasValidated || pingMs != null,
            pingMs = pingMs,
            quality = quality,
            needsRestartHint = needsRestartHint,
            missingPermissions = !hasPhonePerm || !hasLocationPerm
        )
    }

    private fun measureTcpPing(): Long? {
        return try {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 1500)
            }
            System.currentTimeMillis() - start
        } catch (_: Exception) {
            null
        }
    }

    private fun classifyQuality(signalDbm: Int?): SignalQuality {
        if (signalDbm == null) return SignalQuality.NONE
        return when {
            signalDbm >= -85 -> SignalQuality.EXCELLENT
            signalDbm >= -98 -> SignalQuality.GOOD
            signalDbm >= -110 -> SignalQuality.FAIR
            else -> SignalQuality.POOR
        }
    }

    private fun mapNetworkType(type: Int): String = when (type) {
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
        TelephonyManager.NETWORK_TYPE_HSPAP -> "3G HSPA+"
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA -> "3G HSPA"
        TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
        TelephonyManager.NETWORK_TYPE_EDGE -> "2G EDGE"
        TelephonyManager.NETWORK_TYPE_GPRS -> "2G GPRS"
        TelephonyManager.NETWORK_TYPE_UNKNOWN -> "Неизвестно"
        else -> "Мобильная ($type)"
    }
}
