# Prayer Clock

Android home screen widget: an analog clock with the five daily prayer times on its dial.

- Each prayer sits on the 12-hour ring at its time. The hour hand moves toward the next one, shown in gold.
- Resize it for more: dial only, dial with times below, or dial with times beside it.
- Times are calculated on the phone. No internet permission, no tracking.
- 11 calculation methods, standard or Hanafi Asr, and per-prayer minute adjustments.

Requires Android 12 or later.

## Build

Needs JDK 17–23 and the Android SDK (platform 36). Set `ANDROID_HOME`, then:

```sh
./gradlew test installDebug
```

Open **Prayer Clock**, set your location, then tap **Add to home screen**.

Location is saved once. Tap **Use my location** again after travelling.

Prayer times use [Adhan](https://github.com/batoulapps/adhan-java). Check them against your local mosque and adjust if needed.

## License

[MIT](LICENSE)
