package ir.pxcommunity.scaniadtc

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import okhttp3.Request
import org.json.JSONObject

private const val repo = "ImSoheilPx/scaniadtc-app"
data class Release(val tag: String,val code: Int,val sha: String,val size: Long)

fun latest(): Release? {
    val request = Request.Builder().url("https://api.github.com/repos/$repo/releases/latest").build()
    http.newCall(request).execute().use { response ->
        check(response.isSuccessful) { "release_error" }
        val json = JSONObject(response.body!!.string())
        val tag = json.getString("tag_name")
        require(tag.matches(Regex("v[0-9]{1,4}[.][0-9]{1,3}[.][0-9]{1,3}")))
        val (major,minor,patch) = tag.drop(1).split('.').map(String::toInt)
        require(major <= 2000)
        val code = major*1000000+minor*1000+patch
        if (code <= BuildConfig.VERSION_CODE) return null
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.first { it.getString("name") == "scaniadtc-$tag.apk" }
        val hash = apk.getString("digest").removePrefix("sha256:")
        require(hash.matches(Regex("[a-f0-9]{64}")))
        return Release(tag,code,hash,apk.getLong("size"))
    }
}

@Suppress("DEPRECATION")
fun prepareUpdate(context: Context, release: Release, progress: (Int)->Unit): Intent {
    val pm = context.packageManager
    if (!pm.canRequestPackageInstalls()) {
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:${context.packageName}"))
    }
    val folder = File(context.cacheDir,"updates").apply { mkdirs() }
    val file = File(folder,"scaniadtc.apk")
    val url = "https://github.com/$repo/releases/download/${release.tag}/scaniadtc-${release.tag}.apk"
    fetch(Request.Builder().url(url).build(),file,release.size,release.sha,progress)
    val existing = pm.getPackageInfo(context.packageName,PackageManager.GET_SIGNATURES)
    val next = requireNotNull(pm.getPackageArchiveInfo(file.path,PackageManager.GET_SIGNATURES))
    require(next.packageName == existing.packageName && next.versionCode == release.code && next.versionCode > existing.versionCode)
    require(!existing.signatures.isNullOrEmpty() && existing.signatures.contentEquals(next.signatures))
    val uri = FileProvider.getUriForFile(context,context.packageName+".fileprovider",file)
    return Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
