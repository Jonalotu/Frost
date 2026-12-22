# Frost

Friert dein System-Design ein (Einstellungen, Hintergründe, Homescreen-Layout) und lädt es später wieder.

## Starten
1. Ordner in Android Studio (Koala oder neuer) öffnen, Gradle-Sync abwarten.
2. Auf ein Gerät mit Android 11+ installieren.
3. In der App oben rechts auf das Zahnrad tippen und die Berechtigungen erteilen.

## Berechtigungen
- Systemeinstellungen ändern: per Tippen in der App.
- Zugriff auf alle Dateien: per Tippen in der App (nötig, um den Hintergrund auszulesen).
- Erweiterte Einstellungen (Dunkelmodus, Farbthema, Animationen), einmalig per PC:
  `adb shell pm grant app.frost android.permission.WRITE_SECURE_SETTINGS`
- Root (optional): nur für das Homescreen-Layout.

## Grenzen von Android
- Das Layout des Homescreens liegt in der privaten Datenbank des Launchers. Ohne Root kann keine App es lesen.
- Mit Root sichert Frost `databases/` und `shared_prefs/` des Standard-Launchers und stellt sie wieder her.
- Gesichert werden nur Design-relevante Einstellungen (Liste `TRACKED` in `Engine.kt`), keine gerätespezifischen.
- Der Dunkelmodus (`ui_night_mode`) wirkt je nach Gerät erst nach einem Neustart.
