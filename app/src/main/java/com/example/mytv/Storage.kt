package com.example.mytv

import android.content.Context
import android.util.Log
import java.util.Date

class Storage(
	val context: Context,
) {
	companion object {
		const val VERSION = 1
	}

	private val prefs = context.getSharedPreferences(
		BuildConfig.APPLICATION_ID, Context.MODE_PRIVATE
	)

	var token by prefs.sharedPref("")
	var lastSyncTime by prefs.sharedPref(0L)
	var email by prefs.sharedPref("")
	var folderID by prefs.sharedPref("")
	var folderPath by prefs.sharedPref("")
	var isActivated by prefs.sharedPref(false)
	var autoSyncTime by prefs.sharedPref(AutoSyncTime.M15.time)
	var isAutoSync by prefs.sharedPref(true)
	var isTutorial by prefs.sharedPref(true)
	var downloadedList by prefs.sharedPref("")

}

enum class AutoSyncTime(val time: Long, val text: String) {
	M1(1 * 60, "1m"), M5(5 * 60, "5m"),
	M10(10 * 60, "10m"), M15(15 * 60, "15m"),
	M30(30 * 60, "30m"), M60(60 * 60, "60m"),
	H2(2 * 60 * 60, "2h"), H4(4 * 60 * 60, "4h"),
	H8(8 * 60 * 60, "8h"), H12(12 * 60 * 60, "12h"),
	H24(24 * 60 * 60, "24h");

	companion object {
		val list: List<String> = values().map { it.text }
		val selectedPos: Int
			get() = list.indexOf(get(storage.autoSyncTime).text)
		fun get(text: String): AutoSyncTime = values().firstOrNull { it.text == text } ?: M15
		fun get(time: Long): AutoSyncTime = values().firstOrNull { it.time == time } ?: M15
	}
}

fun Storage.saveLastSync(date: Date) {
	lastSyncTime = date.time
}

fun Storage.logout() {
	token = ""
	email = ""
}

val Storage.lastSyncDate: Date?
	get() = if (lastSyncTime == 0L) null else Date().apply {
		time = lastSyncTime
	}

val Storage.nextSyncDate: Date?
	get() {
		lastSyncDate ?: return null
		val nextTime = lastSyncDate!!.time + autoSyncTime * 1000
		return Date().apply {
			time = nextTime
		}
	}

val Storage.isLogin: Boolean
	get() = token.trim().isNotEmpty()

val Storage.needSync: Boolean
	get() = isLogin && folderPath.trim().isNotEmpty() && !isTutorial