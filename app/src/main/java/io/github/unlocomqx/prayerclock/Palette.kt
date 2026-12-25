package io.github.unlocomqx.prayerclock

enum class Palette(
    val face: Int,
    val ink: Int,
    val muted: Int,
    val accent: Int,
    val tick: Int,
    val badge: Int,
    val panel: Int,
    val hourHand: Int,
    val minuteHand: Int,
) {
    LIGHT(
        face = 0xFFFCFCFD.toInt(),
        ink = 0xFF1B1B1D.toInt(),
        muted = 0xFF66696E.toInt(),
        accent = 0xFF0B7A4B.toInt(),
        tick = 0xFFA9ABAF.toInt(),
        badge = 0xFFDCEBE3.toInt(),
        panel = R.drawable.panel,
        hourHand = R.drawable.hand_hour,
        minuteHand = R.drawable.hand_minute,
    ),
    DARK(
        face = 0xFF1C1C1E.toInt(),
        ink = 0xFFF2F2F4.toInt(),
        muted = 0xFFA4A7AC.toInt(),
        accent = 0xFF4CC38A.toInt(),
        tick = 0xFF6B6E73.toInt(),
        badge = 0xFF214033.toInt(),
        panel = R.drawable.panel_dark,
        hourHand = R.drawable.hand_hour_dark,
        minuteHand = R.drawable.hand_minute_dark,
    ),
}
