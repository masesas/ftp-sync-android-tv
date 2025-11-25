package com.example.mytv

import android.annotation.SuppressLint
import android.os.Parcelable
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

fun startOfDay(): Date {
	val calendar = Calendar.getInstance()
	calendar.set(Calendar.HOUR_OF_DAY, 0)
	calendar.set(Calendar.MINUTE, 0)
	calendar.set(Calendar.SECOND, 0)
	calendar.set(Calendar.MILLISECOND, 0)
	return calendar.time
}

fun endOfDay(): Date {
	val calendar = Calendar.getInstance()
	calendar.set(Calendar.HOUR_OF_DAY, 23)
	calendar.set(Calendar.MINUTE, 59)
	calendar.set(Calendar.SECOND, 59)
	calendar.set(Calendar.MILLISECOND, 999)
	return calendar.time
}

enum class MediaType {
	PHOTO, VIDEO
}

data class PlayModel(
	val mediaType: MediaType,
	val name: String,
	val order: Int,
	val animType: AnimType,
	val duration: Long,
	val playRange: Pair<Date, Date>,
	val url: String
)

fun FragmentActivity.getListPlay(): List<PlayModel> {
	try {
		val localSave = storage.downloadedList.split("||")

		val listData1 = LocalFileHelper.convertLocalFilesToDriveFiles()
		val listData = mutableListOf<DriveFile>()
		for (i in listData1) {
			if (localSave.contains(i.name)) {
				listData.add(i)
			}
		}

		var data = listData.map { it.map() }.sortedBy { it.order }
		data = data.filter { it.playRange.first <= Date() && it.playRange.second >= Date() }
		return data
	} catch (e: Throwable) {
		Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show()
		return emptyList()
	} catch (e: Exception) {
		Toast.makeText(this, e.message, Toast.LENGTH_SHORT).show()
		return emptyList()
	}
}

enum class ValidatePattern(val pattern: String) {
	ORDER("""^\d{1,}$"""),
	DURATION("""^\d+[smh]$"""),
	ANIM_TYPE("""^(A[12]|B[12])$"""),
	Time("""^\d{4}$"""),
	Range("""^\d{4}-\d{4}$""")
}

infix fun CharSequence.matches(regex: ValidatePattern): Boolean =
	isNotEmpty() && Regex(regex.pattern).matches(this)

@SuppressLint("SimpleDateFormat")
fun DriveFile.map(): PlayModel {
	val isVideo = isVideo()
	val names = parseLocalFileName()
	val order = names.firstOrNull { it.matches(ValidatePattern.ORDER) }?.toIntOrNull() ?: 9999
	val durationString = names.firstOrNull { it.matches(ValidatePattern.DURATION) } ?: "-1"
	val animTypeString = names.firstOrNull { it.matches(ValidatePattern.ANIM_TYPE) } ?: ""
	val timeString =
		names.firstOrNull { it.matches(ValidatePattern.Time) || it.matches(ValidatePattern.Range) }
			?: ""

	fun String.getDateTime(): Date? {
		val date = SimpleDateFormat("HHmm").parse(this) ?: return null
		return Date().apply {
			hours = date.hours
			minutes = date.minutes
			seconds = 0
		}
	}

	val timeFormat: Pair<Date, Date> = when {
		timeString.contains('-') -> {
			val split = timeString.split('-')
			val startDate = split.firstOrNull()?.getDateTime() ?: startOfDay()
			val endDate = split.lastOrNull()?.getDateTime() ?: endOfDay()
			startDate to endDate
		}

		timeString.isNotEmpty() -> {
			val startDate = timeString.getDateTime() ?: startOfDay()
			val endDate = endOfDay()
			startDate to endDate
		}

		else -> startOfDay() to endOfDay()
	}

	val duration = when (durationString.last()) {
		's' -> durationString.dropLast(1).toInt().toLong()
		'm' -> durationString.dropLast(1).toInt() * 60L
		'h' -> durationString.dropLast(1).toInt() * 60L * 60L
		else -> if (isVideo) -1 else 10L
	}

	val animType = when (animTypeString) {
		"A1" -> AnimType.FADE_IN
		"A2" -> AnimType.FADE_OUT
		"B1" -> AnimType.SLIDE_IN
		"B2" -> AnimType.SLIDE_OUT
		else -> AnimType.NONE
	}

	return PlayModel(
		if (isVideo) MediaType.VIDEO else MediaType.PHOTO,
		name,
		order,
		animType,
		duration,
		timeFormat,
		getLocalPath()
	)
}

fun PlayModel.getUrl(): String {
	return url
}

@Parcelize
data class DriveFiles(
	val kind: String,
	val incompleteSearch: Boolean,
	val files: MutableList<DriveFile>
) : Parcelable

@Parcelize
data class UserInfo(
	val email: String?
) : Parcelable

@Parcelize
data class DriveFile(
	val kind: String,
	val mimeType: String,
	val id: String,
	val name: String,
) : Parcelable {

	companion object {
		val root = DriveFile("drive#file", "application/vnd.google-apps.folder", "root", "root")
	}

	private fun getExt(): String {
		return name.substringAfterLast(".")
	}

	private fun getLocalFile(): File {
		return File(
			LocalFileHelper.getLocalFolder(),
			name
		)
	}

	fun existsLocalFile(): Boolean {
		return getLocalFile().exists()
	}

	fun getLocalPath(): String {
		return getLocalFile().path
	}

	fun isVideo(): Boolean {
		return mimeType.contains("video") || getExt() == "mp4"
	}

	fun getLocalFileNameWithoutExt(): String {
		return name.replace("." + getExt(), "")
	}

	fun parseLocalFileName(): Array<String> {
		val name = getLocalFileNameWithoutExt()
		return name.split('_').toTypedArray()
	}

	fun getNextSceneSecond(): Long {
		return parseLocalFileName()[1].replace("s", "").toInt().toLong() * 1000
	}

	fun getAnimationByCode(): Int {
		return when (parseLocalFileName()[2]) {
			"A1" -> R.anim.fade_in
			"A2" -> R.anim.fade_out
			"B1" -> R.anim.slide_from_right_to_left
			"B2" -> R.anim.slide_from_left_to_right
			else -> R.anim.fade_in
		}
	}

	fun getFileOrder(): Int {
		return parseLocalFileName()[0].toInt()
	}
}

@Parcelize
data class DriveToken(
	@SerializedName("access_token")
	val accessToken: String
) : Parcelable