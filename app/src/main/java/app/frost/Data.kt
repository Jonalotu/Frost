package app.frost

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SettingEntry(val scope: String, val key: String, val value: String)

/** Ein "eingefrorener" Zustand des Systems. */
data class Snapshot(
    val id: String,
    val name: String,
    val createdAt: Long,
    val settings: List<SettingEntry>,
    val hasHomeWallpaper: Boolean,
    val hasLockWallpaper: Boolean,
    val launcherPkg: String?,
    val hasLauncherData: Boolean,
)

/** Speichert Zustände als Ordner: snapshot.json + Hintergrundbilder + Launcher-Archiv. */
class SnapshotStore(ctx: Context) {
    private val root = File(ctx.filesDir, "snapshots").apply { mkdirs() }

    fun dir(id: String) = File(root, id)
    fun home(id: String) = File(dir(id), "wallpaper_home")
    fun lock(id: String) = File(dir(id), "wallpaper_lock")
    fun launcher(id: String) = File(dir(id), "launcher.tar")

    fun list(): List<Snapshot> =
        (root.listFiles() ?: emptyArray())
            .mapNotNull { d -> runCatching { parse(File(d, "snapshot.json").readText()) }.getOrNull() }
            .sortedByDescending { it.createdAt }

    fun write(s: Snapshot) {
        dir(s.id).mkdirs()
        File(dir(s.id), "snapshot.json").writeText(toJson(s).toString())
    }

    fun delete(id: String) {
        dir(id).deleteRecursively()
    }

    private fun toJson(s: Snapshot) = JSONObject().apply {
        put("id", s.id)
        put("name", s.name)
        put("createdAt", s.createdAt)
        put("home", s.hasHomeWallpaper)
        put("lock", s.hasLockWallpaper)
        put("launcherPkg", s.launcherPkg ?: JSONObject.NULL)
        put("launcherData", s.hasLauncherData)
        put(
            "settings",
            JSONArray(s.settings.map { JSONObject().put("s", it.scope).put("k", it.key).put("v", it.value) })
        )
    }

    private fun parse(text: String): Snapshot {
        val j = JSONObject(text)
        val arr = j.getJSONArray("settings")
        return Snapshot(
            id = j.getString("id"),
            name = j.getString("name"),
            createdAt = j.getLong("createdAt"),
            settings = (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                SettingEntry(o.getString("s"), o.getString("k"), o.getString("v"))
            },
            hasHomeWallpaper = j.getBoolean("home"),
            hasLockWallpaper = j.getBoolean("lock"),
            launcherPkg = if (j.isNull("launcherPkg")) null else j.getString("launcherPkg"),
            hasLauncherData = j.getBoolean("launcherData"),
        )
    }
}
