package ir.pxcommunity.scaniadtc

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.stream.JsonReader
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

const val site = "https://scania.pxcommunity.ir"
val http = OkHttpClient.Builder().callTimeout(5, TimeUnit.MINUTES).build()
val gson = Gson()
data class Account(val id: Long, val email: String, val accessUntil: String)
data class Session(val token: String, val account: Account)
data class Texts(val fa: String, val en: String, val ru: String) {
    operator fun get(i: Int) = when(i) { 0 -> fa; 1 -> en; else -> ru }
}
data class SystemInfo(val id: String, val system: String, val name: Texts, val count: Int)
data class Fault(val id: String, val category: String, val code: String, val text: Texts, val url: String)
data class Entry(val id: String, val category: String, val system: String, val code: String, val title: String,val evidence:List<String> = emptyList())
data class Model(val schema: Int, val catalog: String, val idf: Map<String,Double>, val weights: Map<String,Map<String,Double>>)
data class Library(val version: String, val systems: List<SystemInfo>, val entries: List<Entry>, val model: Model?)

fun api(path: String, token: String = "", body: JSONObject? = null): JSONObject {
    val builder = Request.Builder().url("$site/api/$path").header("X-Scania-Client","android")
    if (token.isNotEmpty()) builder.header("Authorization","Bearer $token")
    if (body != null) builder.post(body.toString().toRequestBody("application/json".toMediaType()))
    return http.newCall(builder.build()).execute().use {
        val result = JSONObject(it.body!!.string().ifBlank { "{}" })
        if (!it.isSuccessful) error(result.optString("error","network"))
        result
    }
}

fun fetch(request: Request, file: File, bytes: Long, sha: String, progress: (Int)->Unit) {
    require(bytes in 1L..190_000_000L)
    val digest = MessageDigest.getInstance("SHA-256")
    http.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error(if (response.code == 409) "catalog_changed" else "network")
        val input = response.body!!.byteStream()
        file.outputStream().use { out ->
            val buf = ByteArray(32768)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                check(total <= bytes) { "integrity" }
                digest.update(buf,0,n)
                out.write(buf,0,n)
                progress((total*100/bytes).toInt())
            }
            check(total == bytes && digest.digest().joinToString("") { "%02x".format(java.util.Locale.US,it) } == sha) { "integrity" }
        }
    }
}

class Store(private val ctx: Context): SQLiteOpenHelper(ctx,"reference.db",null,1) {
    val prefs by lazy {
        val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(ctx,"session",key,EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE library(owner INTEGER PRIMARY KEY, version TEXT, systems TEXT)")
        db.execSQL("CREATE TABLE faults(owner INTEGER,id TEXT,cat TEXT,code TEXT,fa TEXT,en TEXT,ru TEXT,url TEXT,terms TEXT,PRIMARY KEY(owner,id))")
        db.execSQL("CREATE TABLE personal(owner INTEGER,id TEXT,saved INTEGER DEFAULT 0,note TEXT DEFAULT '',seen INTEGER DEFAULT 0,PRIMARY KEY(owner,id))")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun install(session: Session, manifest: JSONObject, model: Boolean, progress: (Int)->Unit) {
        val owner = session.account.id
        val version = manifest.getString("version")
        require(version.matches(Regex("[0-9a-f]{64}")))
        val kind = if (model) "model" else "catalog"
        val meta = manifest.getJSONObject(kind)
        val file = File.createTempFile("download",".tmp",ctx.filesDir)
        try {
            val request = Request.Builder().url("$site/api/$kind/download?version=$version")
                .header("Authorization","Bearer ${session.token}").build()
            fetch(request,file,meta.getLong("bytes"),meta.getString("sha256"),progress)
            if (model) {
                val learned = file.reader().use { gson.fromJson(it,Model::class.java) }
                check(learned.schema == 1 && learned.catalog == version && learned.weights.isNotEmpty()) { "format" }
                android.system.Os.rename(file.path,File(ctx.filesDir,"model-$owner").path)
                return
            }
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.execSQL("DELETE FROM faults WHERE owner=?",arrayOf(owner))
                var count = 0
                var systems = emptyList<SystemInfo>()
                var schema = 0
                JsonReader(file.bufferedReader()).use { reader ->
                    reader.beginObject()
                    while (reader.hasNext()) when(reader.nextName()) {
                        "schema" -> schema = reader.nextInt()
                        "categories" -> systems = gson.fromJson<Array<SystemInfo>>(reader,Array<SystemInfo>::class.java).toList()
                        "faults" -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                val f = gson.fromJson<Fault>(reader,Fault::class.java)
                                val t = f.text
                                db.execSQL("INSERT INTO faults VALUES(?,?,?,?,?,?,?,?,?)",arrayOf(owner,f.id,f.category,f.code,t.fa,t.en,t.ru,f.url,
                                    normalize("${t.fa} ${t.en} ${t.ru}")))
                                count++
                            }
                            reader.endArray()
                        }
                        else -> reader.skipValue()
                    }
                    reader.endObject()
                }
                check(schema == 1 && count > 0 && count == manifest.getInt("faultCount") && systems.sumOf { it.count } == count) { "format" }
                db.execSQL("INSERT OR REPLACE INTO library VALUES(?,?,?)",arrayOf(owner,version,gson.toJson(systems)))
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        } finally { file.delete() }
    }

    fun load(owner: Long, lang: Int): Library? {
        val (version,systems) = readableDatabase.rawQuery("SELECT version,systems FROM library WHERE owner=?",arrayOf(owner.toString())).use {
            if (!it.moveToFirst()) return null
            it.getString(0) to gson.fromJson(it.getString(1),Array<SystemInfo>::class.java).toList()
        }
        val names = systems.associate { it.id to it.system }
        val column = listOf("fa","en","ru")[lang]
        val list = mutableListOf<Entry>()
        readableDatabase.rawQuery("SELECT id,cat,code,substr($column,1,160) FROM faults WHERE owner=? ORDER BY cat,length(code),code",arrayOf(owner.toString())).use {
            while (it.moveToNext()) list.add(Entry(it.getString(0),it.getString(1),names[it.getString(1)].orEmpty(),it.getString(2),it.getString(3).substringBefore('\n')))
        }
        val model = runCatching { File(ctx.filesDir,"model-$owner").reader().use { gson.fromJson(it,Model::class.java) } }.getOrNull()
        return Library(version,systems,list,model?.takeIf { it.catalog == version })
    }

    fun detail(owner: Long, item: Entry): Fault =
        readableDatabase.rawQuery("SELECT fa,en,ru,url FROM faults WHERE owner=? AND id=?",arrayOf(owner.toString(),item.id)).use {
            check(it.moveToFirst())
            Fault(item.id,item.category,item.code,Texts(it.getString(0),it.getString(1),it.getString(2)),it.getString(3))
        }

    fun search(owner: Long, library: Library, query: String, assistant: Boolean, options:Options, feedback:Map<String,Set<String>>): List<Entry> {
        val words = normalize(query).replace(Regex("([a-z])(?=[0-9])"),"$1 ").split(' ').filter(String::isNotBlank).distinct().take(20)
        if (words.isEmpty()) return if (assistant) emptyList() else library.entries
        val systems = library.systems.map { it.system.lowercase() }.toSet()
        val chosen = words.filter { it in systems }
        val terms = words.filter { it !in systems && (!assistant || it !in stopWords) }
        val candidates = library.entries.filter { chosen.isEmpty() || it.system.lowercase() in chosen }
        if (terms.isEmpty()) return if (assistant && chosen.isEmpty()) emptyList() else if(assistant)candidates.take(options.limit) else candidates
        val byId = candidates.associateBy { it.id }
        val scores = mutableMapOf<String,Match>()
        val groups = terms.map { term -> if (assistant && options.synonyms) synonyms[term] ?: listOf(term) else listOf(term) }
        val parameters = groups.flatten().distinct()
        val condition = parameters.joinToString(" OR ") { "instr(terms,?)>0 OR instr(code,?)>0" }
        val args = listOf(owner.toString()) + parameters.flatMap { listOf(it,it) }
        readableDatabase.rawQuery("SELECT id,terms FROM faults WHERE owner=? AND ($condition)",args.toTypedArray()).use {
            while (it.moveToNext()) {
                val row = byId[it.getString(0)] ?: continue
                val text = it.getString(1)
                val score = rank(row,text,terms,groups,if (assistant) library.model else null,options.strict)
                if (score.score > 0) scores[row.id] = if(assistant) score.personalized(feedback[row.id]) else score
            }
        }
        return scores.entries.sortedByDescending { it.value.score }.take(if (assistant) options.limit else scores.size).mapNotNull { hit -> byId[hit.key]?.let { if(assistant)it.copy(evidence=hit.value.evidence) else it } }
    }
}
