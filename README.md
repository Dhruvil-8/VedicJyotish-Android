# Vedic Jyotish Android

100% offline Vedic Astrology, Kundli (D1–D60), Panchanga, and Live Vedic Clock + Home Screen Widget for Android, powered by a native Rust calculation engine (`engine/` — `jyotish-ffi`) and Swiss Ephemeris.

- **Backend Calculation Engine**: [Dhruvil-8/vedic-jyotish](https://github.com/Dhruvil-8/vedic-jyotish)
- **Original Web & Full-Stack Project**: [Dhruvil-8/VedicJyotish](https://github.com/Dhruvil-8/VedicJyotish)

## Features
- **Live Vedic Clock & Home Screen Widget**: Ishta Ghati / Vighati / Vipal, Prahar, Muhurta, Sunrise/Sunset.
- **Panchanga & Muhurta**: Tithi, Nakshatra, Yoga, Karana, Vara, Rahu Kaal, Yamagandam, Gulikai, Abhijit Muhurta, Choghadiya, Shubha Hora, Vratha observances.
- **Kundli & Vargas**: North & South Indian charts across D1–D60, Bhava Chalit, Planetary Table, Shadbala, Sarvashtakavarga, Jaimini Karakas/Arudhas, Sphutas, Longevity.
- **Dashas & Yogas**: Vimshottari Mahadasha/Antardasha drill-down, Yogini, Ashtottari, Chara, Kalachakra, Narayana Dashas, Yogas & Doshas.
- **Tools**: Live Gochar Transits, Ashtakoota Guna Milan, Muhurtha Evaluator, Tajaka Varshaphal, Festivals, Eclipses, Pancha Pakshi.
- **Location Resolution**: 120+ offline cities + optional OpenStreetMap Photon API search + AOSP `LocationManager` GPS (no Google Play Services) + manual Lat/Lon/UTC offset.

## Building from Source
1. Install Rust (`aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`), `cargo-ndk`, and Android NDK (`ANDROID_NDK_HOME`).
2. Build native libraries:
   ```bash
   bash scripts/build-native.sh
   ```
3. Build APK:
   ```bash
   ./gradlew assembleRelease
   ```

## License
Licensed under **AGPL-3.0-or-later** (see `LICENSE` and `NOTICE`).
