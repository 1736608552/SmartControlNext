package com.smartcontrol.next.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "smart_control_settings")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class AppSettings(
    val mqttHost: String = "",
    val mqttPort: Int = 1883,
    val mqttUseTls: Boolean = false,
    val mqttUser: String = "",
    val mqttPassword: String = "",
    val mqttClientId: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val selectedDeviceMac: String? = null
) {
    val isMqttConfigured: Boolean
        get() = mqttHost.isNotBlank() && mqttPort in 1..65535

    val brokerUri: String
        get() {
            val cleaned = mqttHost.trim()
                .removePrefix("tcp://")
                .removePrefix("ssl://")
                .trimEnd('/')
            val scheme = if (mqttUseTls) "ssl" else "tcp"
            return "$scheme://$cleaned:$mqttPort"
        }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val MQTT_HOST = stringPreferencesKey("mqtt_host")
        val MQTT_PORT = intPreferencesKey("mqtt_port")
        val MQTT_TLS = booleanPreferencesKey("mqtt_tls")
        val MQTT_USER = stringPreferencesKey("mqtt_user")
        val MQTT_PASSWORD = stringPreferencesKey("mqtt_password")
        val MQTT_CLIENT_ID = stringPreferencesKey("mqtt_client_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SELECTED_DEVICE_MAC = stringPreferencesKey("selected_device_mac")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(rawTheme) }.getOrDefault(ThemeMode.SYSTEM)
        val storedId = prefs[Keys.MQTT_CLIENT_ID]
        AppSettings(
            mqttHost = prefs[Keys.MQTT_HOST].orEmpty(),
            mqttPort = prefs[Keys.MQTT_PORT] ?: 1883,
            mqttUseTls = prefs[Keys.MQTT_TLS] ?: false,
            mqttUser = prefs[Keys.MQTT_USER].orEmpty(),
            mqttPassword = prefs[Keys.MQTT_PASSWORD].orEmpty(),
            mqttClientId = if (storedId.isNullOrBlank()) {
                "SmartControlNext-${UUID.randomUUID().toString().take(8)}"
            } else {
                storedId
            },
            themeMode = theme,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            selectedDeviceMac = prefs[Keys.SELECTED_DEVICE_MAC]
        )
    }

    suspend fun saveMqtt(
        host: String,
        port: Int,
        useTls: Boolean,
        user: String,
        password: String,
        clientId: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MQTT_HOST] = host.trim()
            prefs[Keys.MQTT_PORT] = port
            prefs[Keys.MQTT_TLS] = useTls
            prefs[Keys.MQTT_USER] = user.trim()
            prefs[Keys.MQTT_PASSWORD] = password
            prefs[Keys.MQTT_CLIENT_ID] = clientId.trim().ifBlank {
                "SmartControlNext-${UUID.randomUUID().toString().take(8)}"
            }
        }
    }

    suspend fun saveAppearance(themeMode: ThemeMode, dynamicColor: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = dynamicColor
        }
    }

    suspend fun saveSelectedDeviceMac(mac: String?) {
        context.dataStore.edit { prefs ->
            if (mac.isNullOrBlank()) prefs.remove(Keys.SELECTED_DEVICE_MAC)
            else prefs[Keys.SELECTED_DEVICE_MAC] = mac
        }
    }
}
