package io.github.unlocomqx.prayerclock

import android.content.Context
import android.content.res.Configuration
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

enum class Theme(val label: Int, val day: Palette, val night: Palette) {
    LIGHT(R.string.theme_light, Palette.LIGHT, Palette.LIGHT),
    DARK(R.string.theme_dark, Palette.DARK, Palette.DARK),
    SYSTEM(R.string.theme_system, Palette.LIGHT, Palette.DARK),
}

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val method: Method
        get() = Method.entries.find { it.name == prefs.getString("method", null) }
            ?: Method.forZone(ZoneId.systemDefault())
    val hanafiAsr get() = prefs.getBoolean("hanafi", false)
    val showNumbers get() = prefs.getBoolean("numbers", true)
    val showSeconds get() = prefs.getBoolean("seconds", true)
    val showNext get() = prefs.getBoolean("next", true)
    val theme get() = Theme.entries.find { it.name == prefs.getString("theme", null) } ?: Theme.LIGHT
    val language: String
        get() = prefs.getString("language", null)
            ?: if (Locale.getDefault().language == ARABIC) ARABIC else ENGLISH
    val showRemaining get() = prefs.getBoolean("remaining", false)
    val latitude get() = prefs.getString("latitude", null)?.toDoubleOrNull()
    val longitude get() = prefs.getString("longitude", null)?.toDoubleOrNull()

    fun offset(prayer: Prayer) = prefs.getInt("offset_${prayer.name}", 0)

    fun delay(prayer: Prayer) = prefs.getInt("delay_${prayer.name}", prayer.defaultDelay)

    fun fixedTime(prayer: Prayer): LocalTime? =
        prefs.getInt("fixed_${prayer.name}", -1).takeIf { it >= 0 }?.let { LocalTime.of(it / 60, it % 60) }

    fun settings(): Settings? {
        return Settings(
            latitude ?: return null,
            longitude ?: return null,
            method,
            hanafiAsr,
            Prayer.entries.associateWith(::offset),
            Prayer.entries.associateWith(::delay),
            Prayer.entries.mapNotNull { prayer -> fixedTime(prayer)?.let { prayer to it } }.toMap(),
        )
    }

    fun setLocation(latitude: Double, longitude: Double) = prefs.edit()
        .putString("latitude", latitude.toString())
        .putString("longitude", longitude.toString())
        .apply()

    fun setMethod(method: Method) = prefs.edit().putString("method", method.name).apply()
    fun setHanafiAsr(value: Boolean) = prefs.edit().putBoolean("hanafi", value).apply()
    fun setShowNumbers(value: Boolean) = prefs.edit().putBoolean("numbers", value).apply()
    fun setShowSeconds(value: Boolean) = prefs.edit().putBoolean("seconds", value).apply()
    fun setShowNext(value: Boolean) = prefs.edit().putBoolean("next", value).apply()
    fun setTheme(value: Theme) = prefs.edit().putString("theme", value.name).apply()
    fun setLanguage(value: String) = prefs.edit().putString("language", value).apply()
    fun setShowRemaining(value: Boolean) = prefs.edit().putBoolean("remaining", value).apply()
    fun setOffset(prayer: Prayer, minutes: Int) =
        prefs.edit().putInt("offset_${prayer.name}", minutes).apply()
    fun setDelay(prayer: Prayer, minutes: Int) =
        prefs.edit().putInt("delay_${prayer.name}", minutes).apply()
    fun setFixedTime(prayer: Prayer, time: LocalTime?) =
        prefs.edit().putInt("fixed_${prayer.name}", time?.let { it.hour * 60 + it.minute } ?: -1).apply()

    companion object {
        const val ENGLISH = "en"
        const val ARABIC = "ar"
    }
}

fun Context.localized(): Context {
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(Locale.forLanguageTag(Store(this).language))
    return createConfigurationContext(configuration)
}
