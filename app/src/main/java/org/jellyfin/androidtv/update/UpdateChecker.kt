package org.jellyfin.androidtv.update

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.lifecycle.LifecycleCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.R
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * XpertPlay's update check for the website and GitHub build: once a day, compare this version with the latest
 * GitHub release and offer to download and install it. The Play build turns it off; Play updates the app itself.
 * Android only installs the download over this app if it is signed with the same key.
 */
object UpdateChecker {
	private const val LATEST_RELEASE = "https://api.github.com/repos/MrBPK/jellyfin-androidtv/releases/latest"
	private const val TAG_PREFIX = "xpertplay-v"
	private const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L

	private class Update(val version: String, val apkUrl: String)

	fun checkDaily(activity: Activity, scope: LifecycleCoroutineScope) {
		if (!BuildConfig.UPDATE_CHECK) return
		val prefs = activity.getSharedPreferences("update_check", Context.MODE_PRIVATE)
		val now = System.currentTimeMillis()
		if (now - prefs.getLong("last", 0) < CHECK_INTERVAL_MS) return
		prefs.edit { putLong("last", now) }

		scope.launch {
			val update = withContext(Dispatchers.IO) {
				runCatching { fetchLatest() }.onFailure { Timber.w(it, "Update check failed") }.getOrNull()
			} ?: return@launch
			if (!isNewer(update.version, BuildConfig.VERSION_NAME) || activity.isFinishing) return@launch

			AlertDialog.Builder(activity)
				.setTitle(R.string.update_available_title)
				.setMessage(activity.getString(R.string.update_available_message, update.version))
				.setPositiveButton(R.string.update_now) { _, _ -> download(activity, scope, update) }
				.setNegativeButton(R.string.update_later, null)
				.show()
		}
	}

	private fun fetchLatest(): Update? {
		val release = JSONObject(open(LATEST_RELEASE).bufferedReader().use { it.readText() })
		val tag = release.getString("tag_name")
		if (!tag.startsWith(TAG_PREFIX)) return null
		val assets = release.getJSONArray("assets")
		val apk = (0 until assets.length()).map(assets::getJSONObject).firstOrNull { it.getString("name").endsWith(".apk") }
			?: return null
		return Update(tag.removePrefix(TAG_PREFIX), apk.getString("browser_download_url"))
	}

	private fun open(url: String): InputStream = (URL(url).openConnection() as HttpURLConnection).run {
		connectTimeout = 15_000
		readTimeout = 60_000
		setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream")
		if (responseCode != HttpURLConnection.HTTP_OK) error("HTTP $responseCode for $url")
		inputStream
	}

	private fun download(activity: Activity, scope: LifecycleCoroutineScope, update: Update) {
		Toast.makeText(activity, R.string.update_downloading, Toast.LENGTH_LONG).show()
		scope.launch {
			val apk = File(activity.cacheDir, "updates/XpertPlay.apk")
			val downloaded = withContext(Dispatchers.IO) {
				runCatching {
					apk.parentFile?.mkdirs()
					open(update.apkUrl).use { input -> apk.outputStream().use { input.copyTo(it) } }
				}.onFailure { Timber.w(it, "Update download failed") }.isSuccess
			}
			if (!downloaded) Toast.makeText(activity, R.string.update_failed, Toast.LENGTH_LONG).show()
			else install(activity, apk)
		}
	}

	private fun install(activity: Activity, apk: File) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
			// Android asks once per app; check again on the next start so the update is offered after that.
			activity.getSharedPreferences("update_check", Context.MODE_PRIVATE).edit { remove("last") }
			Toast.makeText(activity, R.string.update_allow_install, Toast.LENGTH_LONG).show()
			runCatching {
				activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
			}.onFailure { Timber.w(it, "No unknown sources setting") }
			return
		}

		val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.updates", apk)
		activity.startActivity(
			Intent(Intent.ACTION_VIEW)
				.setDataAndType(uri, "application/vnd.android.package-archive")
				.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
		)
	}

	/** Release versions such as 1.0.2, compared number by number. */
	internal fun isNewer(candidate: String, current: String): Boolean {
		fun parts(version: String) = version.split('.', '-').map { it.toIntOrNull() ?: 0 }
		val a = parts(candidate)
		val b = parts(current)
		for (i in 0 until maxOf(a.size, b.size)) {
			val x = a.getOrElse(i) { 0 }
			val y = b.getOrElse(i) { 0 }
			if (x != y) return x > y
		}
		return false
	}
}
