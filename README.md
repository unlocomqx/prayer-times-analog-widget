# Prayer Clock

Android home screen widget: an analog clock with the five daily prayer times on its dial.

<p>
  <img src="docs/english.png" width="260" alt="Widget with hour numbers and prayer times below">
  <img src="docs/arabic.png" width="260" alt="Widget in Arabic showing time remaining">
  <img src="docs/dark.png" width="260" alt="Dark theme counting down to the prayer after adhan">
</p>
<p>
  <img src="docs/wide.png" width="420" alt="Wide widget with prayer times beside the dial">
  <img src="docs/minimal.png" width="210" alt="Dial only, without hour numbers">
</p>

Sample times for Makkah, with Dhuhr prayer fixed at 13:00.

- Each prayer sits on the 12-hour ring at its time. A green arc runs from the hour hand to the next one, shrinking as it nears. After adhan, the marker moves to the prayer time and stays the target until then. The times below always show adhan.
- Resize it for more: dial only, dial with times below, or dial with times beside it.
- Show or hide the hour numbers, second hand, and next prayer.
- Show the next time, or the time remaining until it. A megaphone icon means adhan, a praying person means prayer.
- Set the time from adhan to prayer in minutes, or fix a prayer time such as 13:00 for Dhuhr.
- Light, dark, or matching the phone.
- English and Arabic.
- Times are calculated on the phone. No internet permission, no tracking.
- 11 calculation methods, standard or Hanafi Asr, and per-prayer minute adjustments.

Requires Android 12 or later.

## Install

Download the APK from the [latest release](https://github.com/unlocomqx/prayer-times-analog-widget/releases/latest), open it on your phone, and allow installs from that source if asked.

Open **Prayer Clock**, set your location, then tap **Add to home screen**.

Location is saved once. Tap **Use my location** again after travelling.

## Build

Needs JDK 17–23 and the Android SDK (platform 36). Set `ANDROID_HOME`, then:

```sh
./gradlew test installDebug
```

Prayer times use [Adhan](https://github.com/batoulapps/adhan-java). Check them against your local mosque and adjust if needed.

## License

[MIT](LICENSE)
