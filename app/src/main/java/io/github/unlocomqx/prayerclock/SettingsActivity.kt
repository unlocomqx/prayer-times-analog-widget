package io.github.unlocomqx.prayerclock

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.time.ZonedDateTime

class SettingsActivity : Activity() {
    private lateinit var store: Store
    private lateinit var preview: FrameLayout
    private lateinit var latitude: EditText
    private lateinit var longitude: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)

        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(32))
        }
        preview = FrameLayout(this)
        content.addView(preview, LinearLayout.LayoutParams(dp(280), dp(340)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        content.addView(button("Add to home screen", ::pinWidget))

        content.addView(heading("Location"))
        content.addView(button("Use my location", ::requestLocation))
        latitude = numberField("Latitude", store.latitude)
        longitude = numberField("Longitude", store.longitude)
        content.addView(row(latitude, longitude))
        content.addView(button("Save coordinates", ::saveCoordinates))

        content.addView(heading("Calculation"))
        content.addView(Spinner(this).apply {
            adapter = ArrayAdapter(
                context, android.R.layout.simple_spinner_dropdown_item, Method.entries.map { it.label },
            )
            setSelection(store.method.ordinal)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (store.method.ordinal == position) return
                    store.setMethod(Method.entries[position])
                    update()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
        }, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)))
        content.addView(CheckBox(this).apply {
            text = "Hanafi Asr (later)"
            isChecked = store.hanafiAsr
            setOnCheckedChangeListener { _, checked ->
                store.setHanafiAsr(checked)
                update()
            }
        })

        content.addView(heading("Adjust minutes"))
        Prayer.entries.forEach { content.addView(offsetRow(it)) }

        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(content)
        })
    }

    override fun onResume() {
        super.onResume()
        update()
    }

    private fun update() {
        val schedule = store.settings()?.let { scheduleAt(ZonedDateTime.now(), it) }
        val views = PrayerWidget.views(
            this, R.layout.widget_tall, PrayerWidget.renderDial(this, schedule), schedule,
        )
        preview.removeAllViews()
        preview.addView(views.apply(this, preview).apply { isClickable = false })
        PrayerWidget.refresh(this)
    }

    private fun pinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        val pinned = manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(this, PrayerWidget::class.java), null, null)
        if (!pinned) toast("Long-press the home screen and choose Widgets")
    }

    private fun requestLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            readLocation()
        } else {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 1)
        }
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) readLocation()
        else toast("Permission denied. Enter coordinates instead.")
    }

    private fun readLocation() {
        val manager = getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { manager.hasProvider(it) && manager.isProviderEnabled(it) }
        if (provider == null) {
            toast("Turn on location, or enter coordinates")
            return
        }
        try {
            manager.getCurrentLocation(provider, null, mainExecutor) { location ->
                if (location == null) toast("Location not found. Try again.")
                else setLocation(location.latitude, location.longitude)
            }
        } catch (_: SecurityException) {
            toast("Location permission is off")
        }
    }

    private fun saveCoordinates() {
        val lat = latitude.text.toString().toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
        val lon = longitude.text.toString().toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
        if (lat == null || lon == null) toast("Enter valid coordinates") else setLocation(lat, lon)
    }

    private fun setLocation(lat: Double, lon: Double) {
        store.setLocation(lat, lon)
        latitude.setText(lat.toString())
        longitude.setText(lon.toString())
        update()
        toast("Location saved")
    }

    private fun offsetRow(prayer: Prayer): View {
        val value = TextView(this).apply {
            gravity = Gravity.CENTER
            text = store.offset(prayer).toString()
        }
        fun step(label: String, description: String, delta: Int) = Button(this).apply {
            text = label
            contentDescription = "$description ${prayer.label}"
            setOnClickListener {
                val minutes = (store.offset(prayer) + delta).coerceIn(-60, 60)
                store.setOffset(prayer, minutes)
                value.text = minutes.toString()
                update()
            }
        }
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(
                TextView(context).apply { text = prayer.label; textSize = 16f },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
            )
            addView(step("−", "Earlier", -1), LinearLayout.LayoutParams(dp(56), dp(48)))
            addView(value, LinearLayout.LayoutParams(dp(48), WRAP_CONTENT))
            addView(step("+", "Later", 1), LinearLayout.LayoutParams(dp(56), dp(48)))
        }
    }

    private fun heading(label: String) = TextView(this).apply {
        text = label
        textSize = 18f
        setPadding(0, dp(24), 0, dp(4))
        isAccessibilityHeading = true
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun numberField(label: String, value: Double?) = EditText(this).apply {
        hint = label
        inputType = InputType.TYPE_CLASS_NUMBER or
            InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        setText(value?.toString().orEmpty())
    }

    private fun row(vararg children: View) = LinearLayout(this).apply {
        children.forEach { addView(it, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
