package app.frost

import android.Manifest
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.os.Process
import android.provider.Settings
import java.io.File
import java.io.FileInputStream
import java.util.UUID

/** Minimaler su-Helfer. Nur für das Homescreen-Layout nötig. */
object Root {
    @Volatile
    private var cached: Boolean? = null

    fun exec(script: String): Pair<Int, String> = try {
        val p = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor() to out
    } catch (e: Exception) {
        -1 to (e.message ?: "")
    }

    fun available(force: Boolean = false): Boolean {
        if (!force) cached?.let { return it }
        val (code, out) = exec("id")
        return (code == 0 && out.contains("uid=0")).also { cached = it }
    }
}

data class Perms(
    val writeSettings: Boolean,
    val allFiles: Boolean,
    val secure: Boolean,
    val root: Boolean?,
) {
    val basicsOk get() = writeSettings && allFiles

    companion object {
        fun read(ctx: Context, root: Boolean?) = Perms(
            writeSettings = Settings.System.canWrite(ctx),
            allFiles = Environment.isExternalStorageManager(),
            secure = ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
                PackageManager.PERMISSION_GRANTED,
            root = root,
        )
    }
}

internal data class Tracked(val scope: String, val key: String)

/**
 * Bewusst nur Design-relevante Werte. Das ganze Settings-Verzeichnis zurückzuschreiben
 * würde gerätespezifische Dinge (IDs, ADB, Provisioning ...) kaputtmachen.
 */
internal val TRACKED = listOf(
    Tracked("system", "screen_brightness_mode"),
    Tracked("system", "screen_brightness"),
    Tracked("system", "screen_off_timeout"),
    Tracked("system", "font_scale"),
    Tracked("system", "accelerometer_rotation"),
    Tracked("system", "haptic_feedback_enabled"),
    Tracked("system", "sound_effects_enabled"),
    Tracked("system", "lockscreen_sounds_enabled"),
    Tracked("system", "time_12_24"),
    Tracked("secure", "ui_night_mode"),
    Tracked("secure", "theme_customization_overlay_packages"),
    Tracked("secure", "font_weight_adjustment"),
    Tracked("secure", "high_text_contrast_enabled"),
    Tracked("secure", "accessibility_display_daltonizer_enabled"),
    Tracked("secure", "accessibility_display_daltonizer"),
    Tracked("secure", "long_press_timeout"),
    Tracked("global", "animator_duration_scale"),
    Tracked("global", "transition_animation_scale"),
    Tracked("global", "window_animation_scale"),
)

class Engine(private val ctx: Context, private val store: SnapshotStore) {
    private val cr get() = ctx.contentResolver
    private val wm get() = WallpaperManager.getInstance(ctx)

    // ---------- Einfrieren ----------

    fun capture(name: String): Pair<Snapshot, List<String>> {
        val id = UUID.randomUUID().toString().take(8)
        val warn = mutableListOf<String>()
        store.dir(id).mkdirs()

        val entries = TRACKED.mapNotNull { t -> read(t)?.let { SettingEntry(t.scope, t.key, it) } }

        val home = saveWallpaper(WallpaperManager.FLAG_SYSTEM, store.home(id))
        val lock = saveWallpaper(WallpaperManager.FLAG_LOCK, store.lock(id))
        if (!home) {
            warn += "Hintergrund nicht gesichert. Ist „Zugriff auf alle Dateien“ erlaubt? " +
                "Standard- und Live-Hintergründe lassen sich nicht auslesen."
        }

        val pkg = homePkg()
        var launcher = false
        if (pkg != null) {
            if (Root.available()) {
                launcher = backupLauncher(pkg, store.launcher(id))
                if (!launcher) warn += "Homescreen-Layout konnte nicht gesichert werden."
            } else {
                warn += "Homescreen-Layout nicht gesichert. Dafür ist Root nötig."
            }
        }

        val snap = Snapshot(
            id = id,
            name = name,
            createdAt = System.currentTimeMillis(),
            settings = entries,
            hasHomeWallpaper = home,
            hasLockWallpaper = lock,
            launcherPkg = pkg,
            hasLauncherData = launcher,
        )
        return snap to warn
    }

    // ---------- Auftauen ----------

    fun apply(s: Snapshot): List<String> {
        val out = mutableListOf<String>()

        // 1. Hintergründe zuerst: Android 12+ leitet daraus sonst Theme-Farben ab und würde
        //    die danach geschriebenen Theme-Einstellungen überschreiben.
        if (s.hasHomeWallpaper || s.hasLockWallpaper) {
            try {
                if (s.hasHomeWallpaper) {
                    val flags = if (s.hasLockWallpaper) WallpaperManager.FLAG_SYSTEM
                    else WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    store.home(s.id).inputStream().use { wm.setStream(it, null, true, flags) }
                }
                if (s.hasLockWallpaper) {
                    store.lock(s.id).inputStream().use {
                        wm.setStream(it, null, true, WallpaperManager.FLAG_LOCK)
                    }
                }
                out += "Hintergründe wiederhergestellt."
            } catch (e: Exception) {
                out += "Hintergrund-Fehler: ${e.message}"
            }
        } else {
            out += "In diesem Zustand war kein Hintergrund gespeichert."
        }

        // 2. Einstellungen
        var ok = 0
        var fail = 0
        s.settings.forEach { if (write(it)) ok++ else fail++ }
        out += "Einstellungen: $ok angewendet" +
            (if (fail > 0) ", $fail ohne Berechtigung übersprungen." else ".")

        // 3. Homescreen-Layout (Root)
        if (s.hasLauncherData && s.launcherPkg != null) {
            out += if (Root.available() && restoreLauncher(s.launcherPkg, store.launcher(s.id)))
                "Homescreen-Layout wiederhergestellt." else "Homescreen-Layout konnte nicht wiederhergestellt werden."
        }
        return out
    }

    // ---------- Helfer ----------

    private fun read(t: Tracked): String? = try {
        when (t.scope) {
            "system" -> Settings.System.getString(cr, t.key)
            "secure" -> Settings.Secure.getString(cr, t.key)
            else -> Settings.Global.getString(cr, t.key)
        }
    } catch (e: Exception) {
        null
    }

    private fun write(entry: SettingEntry): Boolean = try {
        when (entry.scope) {
            "system" -> Settings.System.putString(cr, entry.key, entry.value)
            "secure" -> Settings.Secure.putString(cr, entry.key, entry.value)
            else -> Settings.Global.putString(cr, entry.key, entry.value)
        }
    } catch (e: Exception) {
        false
    }

    private fun saveWallpaper(flag: Int, out: File): Boolean = try {
        val pfd = wm.getWallpaperFile(flag)
        if (pfd == null) {
            false
        } else {
            pfd.use { p ->
                FileInputStream(p.fileDescriptor).use { i -> out.outputStream().use { o -> i.copyTo(o) } }
            }
            true
        }
    } catch (e: Exception) {
        out.delete()
        false
    }

    private fun homePkg(): String? {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return ctx.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.takeIf { it != "android" }
    }

    private fun backupLauncher(pkg: String, dest: File): Boolean {
        val uid = Process.myUid()
        val script = listOf(
            "cd /data/data/$pkg || exit 1",
            "tar -cf '${dest.absolutePath}' \$(ls -d databases shared_prefs 2>/dev/null)",
            "chown $uid:$uid '${dest.absolutePath}'",
        ).joinToString("\n")
        Root.exec(script)
        return dest.exists() && dest.length() > 0
    }

    private fun restoreLauncher(pkg: String, tar: File): Boolean {
        val script = listOf(
            "am force-stop $pkg",
            "cd /data/data/$pkg || exit 1",
            "U=\$(stat -c %u .)",
            "rm -rf databases shared_prefs",
            "tar -xf '${tar.absolutePath}' || exit 2",
            "chown -R \$U:\$U databases shared_prefs 2>/dev/null",
            "restorecon -R databases shared_prefs 2>/dev/null",
            "input keyevent 3",
        ).joinToString("\n")
        return Root.exec(script).first == 0
    }
}
