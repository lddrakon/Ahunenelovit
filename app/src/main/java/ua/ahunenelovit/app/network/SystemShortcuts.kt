package ua.ahunenelovit.app.network

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

object SystemShortcuts {

    private val radioInfoTargets = listOf(
        ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"),
        ComponentName("com.android.settings", "com.android.settings.RadioInfo"),
        ComponentName("com.android.settings", "com.android.settings.TestingSettings"),
        ComponentName("com.oplus.engineermode", "com.oplus.engineermode.EngineerModeMain"),
        ComponentName("com.oppo.engineermode", "com.oppo.engineermode.EngineerModeMain")
    )

    /**
     * Пытается открыть скрытое системное меню RadioInfo ("Информация о телефоне"),
     * где можно принудительно выставить "LTE only".
     */
    fun openRadioInfo(context: Context): Boolean {
        for (target in radioInfoTargets) {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                component = target
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, intent)) {
                return true
            }
        }
        return false
    }

    /**
     * Открывает настройки мобильной сети для быстрого перезапуска передачи данных.
     */
    fun openMobileNetworkSettings(context: Context): Boolean {
        val intents = listOf(
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS),
            Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        return intents.any { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            tryStartActivity(context, intent)
        }
    }

    /**
     * Открывает панель интернета (Android 10+) или настройки режима полёта,
     * чтобы пользователь мог в 1 тап передёрнуть сеть.
     */
    fun openInternetPanelOrAirplane(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val panelIntent = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, panelIntent)) {
                return true
            }
        }
        val airplaneIntent = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(context, airplaneIntent)
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
