package io.github.unlocomqx.prayerclock

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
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
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.time.ZonedDateTime

class SettingsActivity : Activity() {
    private lateinit var store: Store
    private lateinit var preview: FrameLayout
    private lateinit var latitude: EditText
    private lateinit var longitude: EditText

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        setTitle(R.string.app_name)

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
        content.addView(
            button(R.string.add_to_home, ::pinWidget),
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(16) },
        )

        content.addView(heading(R.string.look))
        content.addView(toggle(R.string.show_numbers, store.showNumbers, store::setShowNumbers))
        content.addView(toggle(R.string.show_seconds, store.showSeconds, store::setShowSeconds))
        val nextStyle = choice(
            listOf(getString(R.string.show_time), getString(R.string.show_remaining)),
            if (store.showRemaining) 1 else 0,
        ) {
            store.setShowRemaining(it == 1)
            update()
        }
        nextStyle.visibility = if (store.showNext) View.VISIBLE else View.GONE
        content.addView(toggle(R.string.show_next, store.showNext) {
            store.setShowNext(it)
            nextStyle.visibility = if (it) View.VISIBLE else View.GONE
        })
        content.addView(nextStyle)

        content.addView(heading(R.string.theme))
        content.addView(choice(Theme.entries.map { getString(it.label) }, store.theme.ordinal) {
            store.setTheme(Theme.entries[it])
            update()
        })

        content.addView(heading(R.string.language))
        val languages = listOf(Store.ENGLISH, Store.ARABIC)
        content.addView(choice(listOf("English", "العربية"), languages.indexOf(store.language)) {
            store.setLanguage(languages[it])
            PrayerWidget.refresh(this)
            recreate()
        })

        content.addView(heading(R.string.location))
        content.addView(button(R.string.use_my_location, ::requestLocation))
        latitude = numberField(R.string.latitude, store.latitude)
        longitude = numberField(R.string.longitude, store.longitude)
        content.addView(row(latitude, longitude))
        content.addView(button(R.string.save_coordinates, ::saveCoordinates))

        content.addView(heading(R.string.calculation))
        content.addView(Spinner(this).apply {
            adapter = ArrayAdapter(
                context, android.R.layout.simple_spinner_item, Method.entries.map { getString(it.label) },
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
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
        content.addView(toggle(R.string.hanafi_asr, store.hanafiAsr, store::setHanafiAsr))

        content.addView(heading(R.string.adjust_minutes))
        Prayer.entries.forEach {
            content.addView(
                offsetRow(it),
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) },
            )
        }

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
        val now = ZonedDateTime.now()
        val schedule = store.settings()?.let { scheduleAt(now, it) }
        val views = PrayerWidget.views(
            this, R.layout.widget_tall, PrayerWidget.renderDial(this, schedule, now), schedule,
        )
        preview.removeAllViews()
        preview.addView(views.apply(this, preview).apply { isClickable = false })
        PrayerWidget.refresh(this)
    }

    private fun pinWidget() {
        val manager = AppWidgetManager.getInstance(this)
        val pinned = manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(this, PrayerWidget::class.java), null, null)
        if (!pinned) toast(R.string.add_to_home_failed)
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
        else toast(R.string.location_denied)
    }

    private fun readLocation() {
        val manager = getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { manager.hasProvider(it) && manager.isProviderEnabled(it) }
        if (provider == null) {
            toast(R.string.location_off)
            return
        }
        try {
            val lastKnown = manager.allProviders.mapNotNull(manager::getLastKnownLocation)
                .maxByOrNull { it.elapsedRealtimeNanos }
            lastKnown?.let { setLocation(rounded(it.latitude), rounded(it.longitude)) } ?: toast(R.string.finding_location)
            manager.getCurrentLocation(provider, null, mainExecutor) { location ->
                if (location != null) setLocation(rounded(location.latitude), rounded(location.longitude))
                else if (lastKnown == null) toast(R.string.location_not_found)
            }
        } catch (_: SecurityException) {
            toast(R.string.location_denied)
        }
    }

    private fun rounded(degrees: Double) = Math.round(degrees * 1000) / 1000.0

    private fun saveCoordinates() {
        val lat = latitude.text.toString().toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
        val lon = longitude.text.toString().toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
        if (lat == null || lon == null) toast(R.string.invalid_coordinates) else setLocation(lat, lon)
    }

    private fun setLocation(lat: Double, lon: Double) {
        store.setLocation(lat, lon)
        latitude.setText(lat.toString())
        longitude.setText(lon.toString())
        update()
        toast(R.string.location_saved)
    }

    private fun offsetRow(prayer: Prayer): View {
        val value = TextView(this).apply {
            gravity = Gravity.CENTER
            text = store.offset(prayer).toString()
        }
        fun step(label: String, description: Int, delta: Int) = Button(this).apply {
            text = label
            contentDescription = getString(description, getString(prayer.label))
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
                TextView(context).apply { setText(prayer.label); textSize = 16f },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
            )
            addView(step("−", R.string.earlier, -1), LinearLayout.LayoutParams(dp(56), dp(48)))
            addView(value, LinearLayout.LayoutParams(dp(48), WRAP_CONTENT))
            addView(step("+", R.string.later, 1), LinearLayout.LayoutParams(dp(56), dp(48)))
        }
    }

    private fun toggle(label: Int, checked: Boolean, save: (Boolean) -> Unit) = Switch(this).apply {
        setText(label)
        textSize = 16f
        minHeight = dp(48)
        isChecked = checked
        setOnCheckedChangeListener { _, value ->
            save(value)
            update()
        }
    }

    private fun choice(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) = RadioGroup(this).apply {
        val buttons = labels.map { label ->
            RadioButton(context).apply { id = View.generateViewId(); text = label; textSize = 16f }
        }
        buttons.forEach(::addView)
        check(buttons[selected].id)
        setOnCheckedChangeListener { _, id -> onSelect(buttons.indexOfFirst { it.id == id }) }
    }

    private fun heading(label: Int) = TextView(this).apply {
        setText(label)
        textSize = 18f
        setPadding(0, dp(24), 0, dp(4))
        isAccessibilityHeading = true
    }

    private fun button(label: Int, action: () -> Unit) = Button(this).apply {
        setText(label)
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun numberField(label: Int, value: Double?) = EditText(this).apply {
        setHint(label)
        inputType = InputType.TYPE_CLASS_NUMBER or
            InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        setText(value?.toString().orEmpty())
    }

    private fun row(vararg children: View) = LinearLayout(this).apply {
        children.forEach { addView(it, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)) }
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
