package app.frost

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SnapshotStore(app)
    private val engine = Engine(app, store)

    var snapshots by mutableStateOf(store.list()); private set
    var perms by mutableStateOf(Perms.read(app, null)); private set
    var busyLabel by mutableStateOf<String?>(null); private set
    var result by mutableStateOf<List<String>?>(null)

    fun thumb(s: Snapshot): File = store.home(s.id)

    fun refreshPerms() {
        perms = Perms.read(getApplication<Application>(), perms.root)
    }

    fun checkRoot() = work("Prüfe Root …") {
        val ok = Root.available(force = true)
        perms = perms.copy(root = ok)
        if (!ok) result = listOf("Kein Root-Zugriff erhalten. Alles andere funktioniert trotzdem.")
    }

    fun freeze(name: String) = work("Friere ein …") {
        val (snap, warn) = engine.capture(name)
        store.write(snap)
        result = listOf("„${snap.name}“ wurde eingefroren.") + warn
    }

    fun load(s: Snapshot) = work("Taue auf …") {
        result = engine.apply(s)
    }

    fun delete(s: Snapshot) = work("Lösche …") {
        store.delete(s.id)
    }

    private fun work(label: String, block: () -> Unit) {
        if (busyLabel != null) return
        busyLabel = label
        viewModelScope.launch(Dispatchers.IO) {
            try {
                block()
            } catch (e: Exception) {
                result = listOf("Fehler: ${e.message}")
            } finally {
                snapshots = store.list()
                busyLabel = null
            }
        }
    }
}
