package ir.pxcommunity.scaniadtc

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import org.json.JSONObject
import java.time.Instant

class Workshop(app: Application): AndroidViewModel(app) {
    private val store = Store(app)
    private val settings = app.getSharedPreferences("settings",0)
    var options by mutableStateOf(runCatching { gson.fromJson(settings.getString("options",null),Options::class.java) }.getOrNull() ?: Options())
        private set
    var feedback by mutableStateOf<Map<String,Set<String>>>(emptyMap())
        private set
    fun teach(item:Entry?)=task {
        val owner=session?.account?.id ?: return@task
        val updated=feedback.toMutableMap()
        if(item==null) updated.clear()
        else if(updated[item.id]==item.evidence.toSet()) updated.remove(item.id)
        else if(item.evidence.isNotEmpty()){
            updated.remove(item.id)
            updated[item.id]=item.evidence.toSet()
            while(updated.size>200)updated.remove(updated.keys.first())
        }
        io { check(store.prefs.edit().putString("learned-$owner",gson.toJson(updated)).commit()) }
        if(session?.account?.id==owner)feedback=updated
    }
    var symptom by mutableStateOf("")
    var submitted by mutableStateOf("")
    fun configure(next:Options) {
        options=next
        settings.edit().putString("options",gson.toJson(next)).apply()
    }
    fun clearHistory()=task {
        val owner=session?.account?.id ?: return@task
        io { store.writableDatabase.execSQL("UPDATE personal SET seen=0 WHERE owner=?",arrayOf(owner)) }
        history=emptyList()
    }
    var lang by mutableIntStateOf(settings.getInt("lang",0))
    var session by mutableStateOf<Session?>(null)
    var library by mutableStateOf<Library?>(null)
    var filter by mutableStateOf("")
    var query by mutableStateOf("")
    var translated by mutableIntStateOf(-1)
    var directory by mutableStateOf<List<SystemInfo>>(emptyList())
    var tab by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
    var progress by mutableIntStateOf(-1)
    var message by mutableStateOf("")
    var selected by mutableStateOf<Entry?>(null)
    var detail by mutableStateOf<Fault?>(null)
    var saved by mutableStateOf(setOf<String>())
    var history by mutableStateOf(listOf<String>())
    var notes by mutableStateOf(mapOf<String,String>())
    var release by mutableStateOf<Release?>(null)
    var active by mutableStateOf(false)
    var available by mutableStateOf<JSONObject?>(null)
    private var checking = false

    init {
        task {
            val value = io { store.prefs.getString("session",null)?.let { gson.fromJson(it,Session::class.java) } }
            if (value != null) {
                enter(value)
                refresh()
            }
        }
        viewModelScope.launch {
            while (true) { checkAccess(); delay(30000) }
        }
        if (BuildConfig.FLAVOR == "direct") checkRelease(true)
    }

    private suspend fun <T> io(action: ()->T) = withContext(Dispatchers.IO) { action() }
    private fun task(action: suspend ()->Unit) {
        if (busy) return
        busy = true
        message = ""
        viewModelScope.launch {
            try { action() }
            catch (e: Exception) {
                if (e.message == "login_required") clear()
                message = e.message ?: "network"
            } finally { busy = false; progress = -1 }
        }
    }

    fun language(index: Int) {
        if (busy) return
        lang = index
        settings.edit().putInt("lang",index).apply()
        session?.let { s -> task { library = io { store.load(s.account.id,index) } } }
    }

    private fun checkAccess() {
        active = session?.let { Instant.now().isBefore(Instant.parse(it.account.accessUntil)) } == true
        if (!active) selected = null
    }

    private suspend fun enter(s: Session) {
        io { check(store.prefs.edit().putString("session",gson.toJson(s)).commit()) }
        feedback=io {
            runCatching {
                val json=JSONObject(store.prefs.getString("learned-"+s.account.id,"{}")?:"{}")
                json.keys().asSequence().associateWith { key ->
                    val terms=json.getJSONArray(key)
                    (0 until terms.length()).map { terms.getString(it) }.toSet()
                }
            }.getOrDefault(emptyMap())
        }
        session = s
        checkAccess()
        refreshDirectory(s)
        library = io { store.load(s.account.id,lang) }
        val bookmarks = mutableSetOf<String>()
        val recent = mutableListOf<String>()
        val memo = mutableMapOf<String,String>()
        io {
            store.readableDatabase.rawQuery("SELECT id,saved,note,seen FROM personal WHERE owner=? ORDER BY seen DESC",arrayOf(s.account.id.toString())).use {
                while (it.moveToNext()) {
                    val id = it.getString(0)
                    if (it.getInt(1) == 1) bookmarks.add(id)
                    if (it.getLong(3) > 0) recent.add(id)
                    memo[id] = it.getString(2)
                }
            }
        }
        saved = bookmarks
        history = recent.take(40)
        notes = memo
    }

    fun auth(email: String,password: String,register: Boolean) = task {
        val body = JSONObject().put("email",email.trim()).put("password",password)
        val path = if (register) "auth/register" else "auth/login"
        enter(io { gson.fromJson(api(path,body=body).toString(),Session::class.java) })
    }

    private fun refreshDirectory(s: Session) {
        viewModelScope.launch {
            val systems = runCatching {
                io {
                    val overview = api("overview")
                    val array = overview.getJSONArray("categories")
                    gson.fromJson(array.toString(),Array<SystemInfo>::class.java).toList() to overview.optInt("translatedCount",-1)
                }
            }.getOrNull() ?: return@launch
            if (session?.token == s.token) { directory = systems.first; translated = systems.second }
        }
    }

    fun refresh() {
        val s = session ?: return
        if (checking) return
        checking = true
        viewModelScope.launch {
            try {
                val account = io { gson.fromJson(api("account",s.token).getJSONObject("account").toString(),Account::class.java) }
                if (session?.token == s.token) {
                    val fresh = s.copy(account=account)
                    store.prefs.edit().putString("session",gson.toJson(fresh)).apply()
                    session = fresh
                    refreshDirectory(fresh)
                    checkAccess()
                }
            } catch (e: Exception) {
                if (e.message == "login_required" && session?.token == s.token) clear()
            } finally { checking = false }
        }
    }

    private fun clear() {
        store.prefs.edit().remove("session").apply()
        feedback=emptyMap()
        session = null
        library = null
        selected = null
        detail = null
        available = null
        saved = emptySet()
        history = emptyList()
        notes = emptyMap()
        translated = -1
        directory = emptyList()
        symptom="";submitted=""
        query = ""
        filter = ""
        tab = 0
        active = false
    }

    fun logout() {
        val token = session?.token ?: return
        clear()
        viewModelScope.launch(Dispatchers.IO) { runCatching { api("auth/logout",token,JSONObject()) } }
    }

    fun download(kind: String) = task {
        val s = requireNotNull(session)
        refreshDirectory(s)
        val manifest = io { api("catalog/manifest",s.token) }
        val same = library?.version == manifest.getString("version")
        if (kind == "check") {
            available = if (same) null else manifest
            if (same) message = "syncDone"
        } else {
            if (kind == "model" && !same) {
                available = manifest
                error("modelOld")
            }
            progress = 0
            val loaded = io {
                try {
                    store.install(s,manifest,kind=="model") { progress = it }
                } catch (e: IllegalStateException) {
                    // A publication can land between the manifest and the download.
                    if(e.message!="catalog_changed") throw e
                    val fresh = api("catalog/manifest",s.token)
                    if(kind=="model" && library?.version!=fresh.getString("version")){
                        available = fresh
                        error("modelOld")
                    }
                    store.install(s,fresh,kind=="model") { progress = it }
                }
                store.load(s.account.id,lang)
            }
            if (session?.token == s.token) {
                library = loaded
                refreshDirectory(s)
                available = null
                message = if (kind=="model") "modelReady" else "syncDone"
            }
        }
    }

    suspend fun search(query: String, assistant: Boolean): List<Entry> {
        val s = session ?: return emptyList()
        val data = library ?: return emptyList()
        return io { store.search(s.account.id,data,query,assistant,options,feedback) }
    }

    fun open(item: Entry) = task {
        val s = requireNotNull(session)
        val result = io { store.detail(s.account.id,item) }
        if (session?.token == s.token && active) {
            detail = result
            selected = item
            history = (listOf(item.id)+history).distinct().take(40)
            record(item.id,item.id in saved,notes[item.id].orEmpty())
        }
    }

    private suspend fun record(id: String,flag: Boolean,note: String) {
        val owner = session?.account?.id ?: return
        io {
            store.writableDatabase.execSQL("INSERT OR REPLACE INTO personal VALUES(?,?,?,?,?)",
                arrayOf(owner,id,if(flag) 1 else 0,note,System.currentTimeMillis()))
        }
    }

    fun save(id: String,flag: Boolean,note: String) = task {
        record(id,flag,note)
        saved = if (flag) saved + id else saved - id
        notes = notes + (id to note)
        message = "noteSaved"
    }

    fun checkRelease(silent: Boolean = false) {
        viewModelScope.launch {
            try {
                release = io { latest() }
                if (!silent && release == null) message = "current"
            } catch (_: Exception) { if (!silent) message = "release_error" }
        }
    }

    fun update(start: (Intent)->Unit) = task {
        val item = requireNotNull(release)
        val intent = io { prepareUpdate(getApplication(),item) { progress = it } }
        if (intent.action == Intent.ACTION_VIEW) release = null else message = "updatePerm"
        start(intent)
    }
}
