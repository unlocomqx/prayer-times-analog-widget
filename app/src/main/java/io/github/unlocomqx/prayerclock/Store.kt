package io.github.unlocomqx.prayerclock

import android.content.Context
import java.time.ZoneId

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val method: Method
        get() = Method.entries.find { it.name == prefs.getString("method", null) }
            ?: Method.forZone(ZoneId.systemDefault())
    val hanafiAsr get() = prefs.getBoolean("hanafi", false)
    val latitude get() = prefs.getString("latitude", null)?.toDoubleOrNull()
    val longitude get() = prefs.getString("longitude", null)?.toDoubleOrNull()

    fun offset(prayer: Prayer) = prefs.getInt("offset_${prayer.name}", 0)

    fun settings(): Settings? {
        return Settings(
            latitude ?: return null,
            longitude ?: return null,
            method,
            hanafiAsr,
            Prayer.entries.associateWith(::offset),
        )
    }

    fun setLocation(latitude: Double, longitude: Double) = prefs.edit()
        .putString("latitude", latitude.toString())
        .putString("longitude", longitude.toString())
        .apply()

    fun setMethod(method: Method) = prefs.edit().putString("method", method.name).apply()
    fun setHanafiAsr(value: Boolean) = prefs.edit().putBoolean("hanafi", value).apply()
    fun setOffset(prayer: Prayer, minutes: Int) =
        prefs.edit().putInt("offset_${prayer.name}", minutes).apply()
}
